package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Model.producto;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class CheckoutService {

    private static final int MAX_ITEMS = 50;
    private static final int MAX_QUANTITY_PER_ITEM = 1000;

    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final DisenoService disenoService;

    public CheckoutService(
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            DisenoService disenoService
    ) {
        this.clienteRepository = clienteRepository;
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.disenoService = disenoService;
    }

    @Transactional
    public CheckoutPedidoResponse registrarPedido(CheckoutPedidoRequest request) {
        return registrarPedido(request, List.of());
    }

    @Transactional
    public CheckoutPedidoResponse registrarPedido(
            CheckoutPedidoRequest request,
            List<MultipartFile> archivos
    ) {
        validarSolicitud(request);
        List<DisenoService.ArchivoValidado> archivosValidados = disenoService.validarArchivos(archivos);

        String nombre = request.nombre().trim();
        String telefono = normalizarTelefono(request.telefono());
        String email = normalizarEmail(request.email());
        String formaEntrega = request.formaEntrega().trim().toLowerCase();
        String direccion = textoOpcional(request.direccionEntrega());
        String notas = textoOpcional(request.notas());

        if (!formaEntrega.equals("retiro") && !formaEntrega.equals("envio")) {
            throw error(HttpStatus.BAD_REQUEST, "Elegí una forma de entrega válida.");
        }
        if (formaEntrega.equals("envio") && direccion.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "La dirección es obligatoria para el envío.");
        }
        if (direccion.length() > 250) {
            throw error(HttpStatus.BAD_REQUEST, "La dirección no puede superar los 250 caracteres.");
        }
        if (notas.length() > 2000) {
            throw error(HttpStatus.BAD_REQUEST, "Las notas no pueden superar los 2000 caracteres.");
        }

        List<ResolvedItem> resolvedItems = new ArrayList<>();
        Map<Integer, Integer> requestedByProduct = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        int totalQuantity = 0;

        int cantidadArchivosReferenciados = 0;
        boolean[] archivosUsados = new boolean[archivosValidados.size()];
        for (CheckoutPedidoRequest.Item item : request.items()) {
            if (item == null || item.productoId() == null || item.productoId() <= 0) {
                throw error(HttpStatus.BAD_REQUEST, "El carrito contiene un producto inválido.");
            }
            if (item.cantidad() == null || item.cantidad() < 1
                    || item.cantidad() > MAX_QUANTITY_PER_ITEM) {
                throw error(HttpStatus.BAD_REQUEST, "La cantidad de cada producto debe estar entre 1 y 1000.");
            }

            String itemNotes = textoOpcional(item.notas());
            if (itemNotes.length() > 1000) {
                throw error(HttpStatus.BAD_REQUEST, "Las notas de un producto no pueden superar los 1000 caracteres.");
            }
            List<CheckoutPedidoRequest.Unidad> unidades = item.unidades() == null ? List.of() : item.unidades();
            if (!unidades.isEmpty() && unidades.size() != item.cantidad()) {
                throw error(HttpStatus.BAD_REQUEST,
                        "La cantidad de diseños por unidad debe coincidir con la cantidad del producto.");
            }
            List<ResolvedUnit> resolvedUnits = new ArrayList<>();
            for (int unitIndex = 0; unitIndex < item.cantidad(); unitIndex++) {
                CheckoutPedidoRequest.Unidad unit = unidades.isEmpty()
                        ? new CheckoutPedidoRequest.Unidad(null, "")
                        : unidades.get(unitIndex);
                if (unit == null) {
                    throw error(HttpStatus.BAD_REQUEST, "Una unidad del pedido es inválida.");
                }
                String unitNotes = textoOpcional(unit.notas());
                if (unitNotes.length() > 1000) {
                    throw error(HttpStatus.BAD_REQUEST, "Las notas de diseño no pueden superar los 1000 caracteres.");
                }
                DisenoService.ArchivoValidado design = null;
                if (unit.disenoArchivoIndex() != null) {
                    int fileIndex = unit.disenoArchivoIndex();
                    if (fileIndex < 0 || fileIndex >= archivosValidados.size() || archivosUsados[fileIndex]) {
                        throw error(HttpStatus.BAD_REQUEST, "La referencia a un diseño adjunto no es válida.");
                    }
                    archivosUsados[fileIndex] = true;
                    cantidadArchivosReferenciados++;
                    design = archivosValidados.get(fileIndex);
                }
                resolvedUnits.add(new ResolvedUnit(unitIndex + 1, unitNotes, design));
            }

            producto productoActual = productoRepository.findById(item.productoId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Uno de los productos ya no está disponible."));

            if (!productoActual.isPublicado() || productoActual.getStock() <= 0) {
                throw error(HttpStatus.CONFLICT,
                        productoActual.getNombre() + " ya no está disponible.");
            }
            if (!Double.isFinite(productoActual.getPrecio()) || productoActual.getPrecio() <= 0) {
                throw error(HttpStatus.CONFLICT,
                        "No se puede pedir " + productoActual.getNombre() + " porque no tiene un precio válido.");
            }

            requestedByProduct.merge(productoActual.getId(), item.cantidad(), Integer::sum);
            BigDecimal subtotal = BigDecimal.valueOf(productoActual.getPrecio())
                    .multiply(BigDecimal.valueOf(item.cantidad()));
            total = total.add(subtotal);
            totalQuantity += item.cantidad();
            resolvedItems.add(new ResolvedItem(productoActual, item.cantidad(), itemNotes, resolvedUnits));
        }

        if (cantidadArchivosReferenciados != archivosValidados.size()) {
            throw error(HttpStatus.BAD_REQUEST, "Hay diseños adjuntos que no están asociados a una unidad.");
        }

        for (Map.Entry<Integer, Integer> requested : requestedByProduct.entrySet()) {
            producto productoActual = resolvedItems.stream()
                    .map(ResolvedItem::producto)
                    .filter(producto -> producto.getId() == requested.getKey())
                    .findFirst()
                    .orElseThrow();

            if (requested.getValue() > productoActual.getStock()) {
                throw error(HttpStatus.CONFLICT,
                        "No hay stock suficiente de " + productoActual.getNombre()
                                + ". Disponible: " + productoActual.getStock() + ".");
            }
        }

        if (!Double.isFinite(total.doubleValue())) {
            throw error(HttpStatus.CONFLICT, "El total del pedido excede el monto permitido.");
        }

        Cliente cliente = obtenerOActualizarCliente(nombre, telefono, email, direccion);
        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setCantidad(totalQuantity);
        pedido.setMonto(total.doubleValue());
        pedido.setEstado("pendiente");
        pedido.setPagado(false);
        pedido.setFechaEntrega(null);
        pedido.setEmailContacto(email.isBlank() ? null : email);
        pedido.setFormaEntrega(formaEntrega);
        pedido.setDireccionEntrega(formaEntrega.equals("envio") ? direccion : null);
        pedido.setNotas(notas.isBlank() ? null : notas);
        pedido.setDetalle("Pedido web con " + resolvedItems.size() + " artículos");

        for (ResolvedItem resolved : resolvedItems) {
            PedidoItem pedidoItem = new PedidoItem();
            pedidoItem.setPedido(pedido);
            pedidoItem.setProductoId(resolved.producto().getId());
            pedidoItem.setNombreProducto(resolved.producto().getNombre());
            pedidoItem.setPrecioUnitario(resolved.producto().getPrecio());
            pedidoItem.setCantidad(resolved.cantidad());
            pedidoItem.setNotas(resolved.notas().isBlank() ? null : resolved.notas());
            pedido.getItems().add(pedidoItem);
        }

        Pedido guardado = pedidoRepository.save(pedido);
        List<String> archivosGuardados = new ArrayList<>();
        try {
            for (int itemIndex = 0; itemIndex < resolvedItems.size(); itemIndex++) {
                PedidoItem pedidoItem = guardado.getItems().get(itemIndex);
                List<ResolvedUnit> unidades = resolvedItems.get(itemIndex).unidades();
                for (ResolvedUnit unidad : unidades) {
                    if (unidad.archivo() == null && unidad.notas().isBlank()) {
                        continue;
                    }
                    PedidoItemDiseno diseno = new PedidoItemDiseno();
                    diseno.setPedidoItem(pedidoItem);
                    diseno.setNumeroUnidad(unidad.numeroUnidad());
                    diseno.setNotas(unidad.notas().isBlank() ? null : unidad.notas());
                    if (unidad.archivo() != null) {
                        diseno.setNombreArchivo(unidad.archivo().nombreArchivo());
                        diseno.setTipoContenido(unidad.archivo().tipoContenido());
                    }
                    PedidoItemDiseno guardadoDiseno = disenoService.guardarDiseno(diseno, unidad.archivo());
                    if (guardadoDiseno.getClaveAlmacenamiento() != null) {
                        archivosGuardados.add(guardadoDiseno.getClaveAlmacenamiento());
                    }
                }
            }
        } catch (RuntimeException exception) {
            for (String clave : archivosGuardados) {
                try {
                    disenoService.eliminarAlmacenamiento(clave);
                } catch (RuntimeException limpiezaException) {
                    exception.addSuppressed(limpiezaException);
                }
            }
            throw exception;
        }
        return new CheckoutPedidoResponse(
                guardado.getId(),
                guardado.getEstado(),
                resolvedItems.size(),
                total.doubleValue()
        );
    }

    private Cliente obtenerOActualizarCliente(String nombre, String telefono, String email, String direccion) {
        Optional<Cliente> existente = email.isBlank()
                ? Optional.empty()
                : clienteRepository.findByEmailIgnoreCase(email);

        if (existente.isEmpty()) {
            existente = clienteRepository.findFirstByTelefonoOrderByIdAsc(telefono);
        }

        Cliente cliente = existente.orElseGet(Cliente::new);
        cliente.setNombre(nombre);
        cliente.setTelefono(telefono);
        if (!email.isBlank()) {
            cliente.setEmail(email);
        }
        if (!direccion.isBlank()) {
            cliente.setDireccion(direccion);
        }
        if (cliente.getFechaAlta() == null) {
            cliente.setFechaAlta(LocalDate.now());
        }
        return clienteRepository.save(cliente);
    }

    private void validarSolicitud(CheckoutPedidoRequest request) {
        if (request == null) {
            throw error(HttpStatus.BAD_REQUEST, "No se recibieron los datos del pedido.");
        }
        if (request.nombre() == null || request.nombre().isBlank() || request.nombre().trim().length() > 120) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un nombre válido (máximo 120 caracteres).");
        }
        if (request.telefono() == null
                || !request.telefono().trim().matches("[+0-9() .-]{7,25}")) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un teléfono válido.");
        }
        int digitosTelefono = request.telefono().replaceAll("\\D", "").length();
        if (digitosTelefono < 7 || digitosTelefono > 15) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un teléfono válido.");
        }
        String email = normalizarEmail(request.email());
        if (!email.isBlank() && (email.length() > 254
                || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un email válido.");
        }
        if (request.items() == null || request.items().isEmpty() || request.items().size() > MAX_ITEMS) {
            throw error(HttpStatus.BAD_REQUEST, "El pedido debe tener entre 1 y 50 productos.");
        }
        if (request.formaEntrega() == null || request.formaEntrega().isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "Elegí una forma de entrega.");
        }
    }

    private String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizarTelefono(String telefono) {
        return telefono.replaceAll("\\D", "");
    }

    private String textoOpcional(String value) {
        return value == null ? "" : value.trim();
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record ResolvedItem(
            producto producto,
            int cantidad,
            String notas,
            List<ResolvedUnit> unidades
    ) {
    }

    private record ResolvedUnit(int numeroUnidad, String notas, DisenoService.ArchivoValidado archivo) {
    }
}
