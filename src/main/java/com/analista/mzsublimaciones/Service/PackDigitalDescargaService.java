package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.ClienteDescargaDto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PedidoItemRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.NoSuchFileException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servicio de autorización anti-IDOR, verificación de saldo saldado al 100% y streaming seguro
 * de packs digitales comprados por clientes ({@link TipoProducto#DIGITAL_PACK}).
 */
@Service
public class PackDigitalDescargaService {

    private static final String PRIVATE_PACKS_PREFIX = "private/packs-digitales/";
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final PedidoItemRepository pedidoItemRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final ObjectStorageService objectStorageService;

    public PackDigitalDescargaService(
            PedidoItemRepository pedidoItemRepository,
            ProductoRepository productoRepository,
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            ObjectStorageService objectStorageService
    ) {
        this.pedidoItemRepository = pedidoItemRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.objectStorageService = objectStorageService;
    }

    @Transactional(readOnly = true)
    public List<ClienteDescargaDto> listarDescargasCliente(String usuarioEmail) {
        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        Cliente cliente = clienteRepository.findByUsuarioId(usuario.getId())
                .or(() -> clienteRepository.findByEmailIgnoreCase(usuario.getEmail()))
                .orElse(null);

        if (cliente == null) {
            return List.of();
        }

        List<PedidoItem> items = pedidoItemRepository.findByPedidoClienteIdOrderByIdDesc(cliente.getId());
        if (items.isEmpty()) {
            return List.of();
        }

        Set<Integer> productoIds = items.stream()
                .map(PedidoItem::getProductoId)
                .collect(Collectors.toSet());
        Map<Integer, Producto> productosPorId = productoRepository.findAllById(productoIds).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));

        return items.stream()
                .filter(item -> item.getPedido() != null && !esPedidoCancelado(item.getPedido()))
                .filter(item -> {
                    Producto producto = productosPorId.get(item.getProductoId());
                    return producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK;
                })
                .map(item -> toClienteDescargaDto(item, productosPorId.get(item.getProductoId())))
                .toList();
    }

    @Transactional
    public DescargaPackPreparada prepararDescargaSegura(Integer detalleId, String usuarioEmail) {
        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        if (detalleId == null) {
            throw error(HttpStatus.NOT_FOUND, "Detalle de compra no encontrado");
        }

        PedidoItem item = pedidoItemRepository.findById(detalleId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Detalle de compra no encontrado"));

        Producto producto = productoRepository.findById(item.getProductoId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pack digital no encontrado"));

        if (producto.getTipo() != TipoProducto.DIGITAL_PACK) {
            throw error(HttpStatus.BAD_REQUEST, "El ítem solicitado no corresponde a un pack digital");
        }

        Pedido pedido = item.getPedido();
        if (usuario.getRol() != Rol.ADMIN) {
            validarPropiedadAntiIdor(pedido, usuario);
        }

        if (!estaDescargaDesbloqueada(pedido, item)) {
            throw error(HttpStatus.CONFLICT, "La descarga se habilita únicamente al saldar el 100% del pedido");
        }

        String storageKey = producto.getArchivoDigitalKey();
        validarClavePrivadaPack(storageKey);

        StoredObject stored;
        try {
            stored = objectStorageService.openStream(storageKey);
        } catch (NoSuchFileException ex) {
            throw error(HttpStatus.NOT_FOUND, "El archivo del pack digital no está disponible");
        } catch (IllegalArgumentException ex) {
            throw error(HttpStatus.BAD_REQUEST, "El archivo del pack digital no está disponible");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo abrir el stream del pack digital", ex);
        }

        item.setDescargasRealizadas(item.getDescargasRealizadas() + 1);
        item.setUltimaDescargaEn(LocalDateTime.now());
        pedidoItemRepository.save(item);

        String nombreArchivo = resolverNombreDescarga(producto, stored);
        String contentType = resolverContentTypeDescarga(producto, stored);
        return new DescargaPackPreparada(stored, nombreArchivo, contentType, stored.sizeBytes());
    }

    private Usuario resolverUsuarioAutenticado(String usuarioEmail) {
        if (usuarioEmail == null || usuarioEmail.isBlank()) {
            throw error(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        Usuario usuario = usuarioRepository.findByEmail(usuarioEmail.trim())
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Usuario no autenticado"));
        if (!usuario.isActivo()) {
            throw error(HttpStatus.FORBIDDEN, "La cuenta se encuentra deshabilitada");
        }
        return usuario;
    }

    private void validarPropiedadAntiIdor(Pedido pedido, Usuario usuario) {
        if (pedido == null || pedido.getCliente() == null) {
            throw error(HttpStatus.FORBIDDEN, "No tenés permiso para descargar este pack digital");
        }
        Cliente propietario = pedido.getCliente();
        if (propietario.getUsuario() != null) {
            if (!propietario.getUsuario().getId().equals(usuario.getId())) {
                throw error(HttpStatus.FORBIDDEN, "No tenés permiso para descargar este pack digital");
            }
            return;
        }
        if (propietario.getEmail() == null || !propietario.getEmail().equalsIgnoreCase(usuario.getEmail())) {
            throw error(HttpStatus.FORBIDDEN, "No tenés permiso para descargar este pack digital");
        }
    }

    private boolean estaDescargaDesbloqueada(Pedido pedido, PedidoItem item) {
        if (pedido == null || esPedidoCancelado(pedido)) {
            return false;
        }
        BigDecimal saldo = resolverSaldoPendiente(pedido);
        return item.isDescargaHabilitada()
                && saldo.compareTo(BigDecimal.ZERO) <= 0
                && pedido.isPagado();
    }

    private boolean esPedidoCancelado(Pedido pedido) {
        return pedido.getEstado() != null && "cancelado".equalsIgnoreCase(pedido.getEstado().trim());
    }

    private BigDecimal resolverSaldoPendiente(Pedido pedido) {
        double raw = Math.max(0.0, pedido.getSaldoRestante());
        return BigDecimal.valueOf(raw).setScale(2, RoundingMode.HALF_UP);
    }

    private void validarClavePrivadaPack(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw error(HttpStatus.NOT_FOUND, "El archivo del pack digital no está disponible");
        }
        if (!storageKey.startsWith(PRIVATE_PACKS_PREFIX)
                || storageKey.length() <= PRIVATE_PACKS_PREFIX.length()
                || storageKey.contains("..")
                || storageKey.contains("\\")) {
            throw error(HttpStatus.BAD_REQUEST, "Clave de pack digital inválida");
        }
    }

    private String resolverNombreDescarga(Producto producto, StoredObject stored) {
        String candidate = producto.getArchivoDigitalNombre();
        if (candidate == null || candidate.isBlank()) {
            String key = stored.key();
            candidate = key != null && key.contains("/") ? key.substring(key.lastIndexOf('/') + 1) : "pack.rar";
        }
        return candidate.replaceAll("[\\r\\n\"\\\\/]", "_");
    }

    private String resolverContentTypeDescarga(Producto producto, StoredObject stored) {
        if (producto.getArchivoDigitalContentType() != null && !producto.getArchivoDigitalContentType().isBlank()) {
            return producto.getArchivoDigitalContentType();
        }
        if (stored.contentType() != null && !stored.contentType().isBlank()) {
            return stored.contentType();
        }
        return "application/octet-stream";
    }

    private ClienteDescargaDto toClienteDescargaDto(PedidoItem item, Producto producto) {
        Pedido pedido = item.getPedido();
        BigDecimal total = BigDecimal.valueOf(Math.max(0.0, pedido.getMonto())).setScale(2, RoundingMode.HALF_UP);
        BigDecimal saldo = resolverSaldoPendiente(pedido);
        boolean habilitada = estaDescargaDesbloqueada(pedido, item);
        String url = habilitada ? "/cliente/packs/descargar/" + item.getId() : null;

        return new ClienteDescargaDto(
                item.getId(),
                pedido.getId(),
                producto.getId(),
                producto.getNombre(),
                producto.getImagenPortadaUrl() != null ? producto.getImagenPortadaUrl() : producto.getFoto(),
                producto.getArchivoDigitalNombre(),
                producto.getArchivoDigitalTamanoBytes(),
                pedido.getEstadoFinanciero(),
                total.compareTo(BigDecimal.ZERO) == 0 ? ZERO : total,
                saldo.compareTo(BigDecimal.ZERO) == 0 ? ZERO : saldo,
                habilitada,
                url,
                item.getDescargasRealizadas()
        );
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    public record DescargaPackPreparada(
            StoredObject storedObject,
            String nombreArchivo,
            String contentType,
            long tamanoBytes
    ) {
    }
}
