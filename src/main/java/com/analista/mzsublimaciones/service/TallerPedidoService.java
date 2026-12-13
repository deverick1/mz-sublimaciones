package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CambiarEstadoTallerRequest;
import com.analista.mzsublimaciones.dto.request.CancelarPedidoTallerRequest;
import com.analista.mzsublimaciones.dto.response.TallerArchivoDto;
import com.analista.mzsublimaciones.dto.response.TallerItemDetalleDto;
import com.analista.mzsublimaciones.dto.response.TallerPedidoDetalleResponse;
import com.analista.mzsublimaciones.dto.response.TallerPedidoResumenDto;
import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.InsumoBase;
import com.analista.mzsublimaciones.model.MovimientoStock;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.TipoMovimientoStock;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Servicio operativo de Taller ({@code RF09}, {@code RF10}, {@code RF11}, {@code CU05}, {@code RNF01}):
 * gestiona la cola priorizada por reposición de stock, la máquina de estados operativos
 * {@code CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO}, el bloqueo de entrega física
 * cuando existe saldo pendiente, la cancelación con reintegro de stock de insumos y
 * el ocultamiento estricto de costos/ganancias al rol {@link Rol#EMPLEADO}.
 */
@Service
public class TallerPedidoService {

    private static final String DESCARGA_PRIVADA_PREFIX = "/api/pedidos/disenos/privado?storageKey=";

    private final PedidoRepository pedidoRepository;
    private final DetallePedidoArchivoRepository archivoRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final UsuarioRepository usuarioRepository;
    private final ApplicationEventPublisher eventPublisher;

    public TallerPedidoService(
            PedidoRepository pedidoRepository,
            DetallePedidoArchivoRepository archivoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            UsuarioRepository usuarioRepository
    ) {
        this(
                pedidoRepository,
                archivoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository,
                null
        );
    }

    @Autowired
    public TallerPedidoService(
            PedidoRepository pedidoRepository,
            DetallePedidoArchivoRepository archivoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            UsuarioRepository usuarioRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.pedidoRepository = pedidoRepository;
        this.archivoRepository = archivoRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.usuarioRepository = usuarioRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<TallerPedidoResumenDto> listarColaTaller(
            EstadoPedidoV3 estadoV3,
            Boolean requiereReposicion,
            CanalPedido canal
    ) {
        return pedidoRepository.findColaTaller(estadoV3, requiereReposicion, canal).stream()
                .map(this::mapearResumen)
                .toList();
    }

    @Transactional(readOnly = true)
    public TallerPedidoDetalleResponse obtenerDetalleTaller(Integer pedidoId, String operadorEmail) {
        PedidoConOperador contexto = cargarPedidoYOperador(pedidoId, operadorEmail, false);
        return mapearDetalle(contexto.pedido(), contexto.operador());
    }

    @Transactional
    public TallerPedidoDetalleResponse avanzarEstado(
            Integer pedidoId,
            CambiarEstadoTallerRequest request,
            String operadorEmail
    ) {
        if (request == null || request.nuevoEstado() == null) {
            throw error(HttpStatus.BAD_REQUEST, "El nuevo estado de taller es obligatorio");
        }
        PedidoConOperador contexto = cargarPedidoYOperador(pedidoId, operadorEmail, true);
        Pedido pedido = contexto.pedido();
        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);
        transicionarEstado(pedido, request.nuevoEstado());
        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher,
                guardado,
                estadoAnterior,
                guardado.getEstadoV3()
        );
        if (guardado.getEstadoV3() == EstadoPedidoV3.TERMINADO) {
            PedidoAcreditacionSupport.publicarNotificacionSiAplica(
                    eventPublisher,
                    guardado,
                    TipoNotificacionEmail.PEDIDO_TERMINADO
            );
        }
        return mapearDetalle(guardado, contexto.operador());
    }

    @Transactional
    public TallerPedidoDetalleResponse cancelarPedido(
            Integer pedidoId,
            CancelarPedidoTallerRequest request,
            String operadorEmail
    ) {
        PedidoConOperador contexto = cargarPedidoYOperador(pedidoId, operadorEmail, true);
        Pedido pedido = contexto.pedido();
        Usuario operador = contexto.operador();

        if (!esCancelableEnTaller(pedido)) {
            throw error(HttpStatus.CONFLICT,
                    "No se puede cancelar un pedido terminado, entregado, digital pagado o ya cancelado");
        }

        if (pedido.isStockDescontado() && pedido.getItems() != null) {
            String motivo = resolverMotivoCancelacion(request, pedido);
            for (PedidoItem item : pedido.getItems()) {
                if (item != null && item.getInsumoBaseId() != null && item.getCantidad() > 0) {
                    reintegrarStockInsumo(item, pedido, operador, motivo);
                }
            }
            pedido.setStockDescontado(false);
            pedido.setRequiereReposicion(false);
        }

        if (pedido.getItems() != null) {
            for (PedidoItem item : pedido.getItems()) {
                if (item != null) {
                    item.setDescargaHabilitada(false);
                }
            }
        }

        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);
        pedido.setEstadoV3(EstadoPedidoV3.CANCELADO);
        pedido.setEstado("cancelado");

        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher,
                guardado,
                estadoAnterior,
                guardado.getEstadoV3()
        );
        return mapearDetalle(guardado, operador);
    }

    private void transicionarEstado(Pedido pedido, EstadoPedidoV3 destino) {
        EstadoPedidoV3 actual = pedido.getEstadoV3();
        if (actual == EstadoPedidoV3.CONFIRMADO && destino == EstadoPedidoV3.EN_PRODUCCION) {
            pedido.setEstadoV3(EstadoPedidoV3.EN_PRODUCCION);
            pedido.setEstado("produccion");
            if (pedido.getFechaInicioProduccion() == null) {
                pedido.setFechaInicioProduccion(LocalDateTime.now());
            }
            return;
        }
        if (actual == EstadoPedidoV3.EN_PRODUCCION && destino == EstadoPedidoV3.TERMINADO) {
            pedido.setEstadoV3(EstadoPedidoV3.TERMINADO);
            pedido.setEstado("terminado");
            return;
        }
        if (actual == EstadoPedidoV3.TERMINADO && destino == EstadoPedidoV3.ENTREGADO) {
            BigDecimal saldoPendiente = PedidoAcreditacionSupport.resolverSaldoPendiente(pedido);
            if (saldoPendiente.compareTo(BigDecimal.ZERO) > 0 || !pedido.isPagado()) {
                throw error(HttpStatus.CONFLICT, "No se puede marcar como ENTREGADO un pedido con saldo pendiente");
            }
            pedido.setEstadoV3(EstadoPedidoV3.ENTREGADO);
            pedido.setEstado("entregado");
            return;
        }
        throw error(HttpStatus.CONFLICT, "Transición de estado de taller no permitida");
    }

    private PedidoConOperador cargarPedidoYOperador(Integer pedidoId, String operadorEmail, boolean forUpdate) {
        if (pedidoId == null) {
            throw error(HttpStatus.NOT_FOUND, "Pedido no encontrado");
        }
        Optional<Usuario> operadorOpt = buscarOperadorOpcional(operadorEmail);
        Optional<Pedido> pedidoOpt = forUpdate
                ? pedidoRepository.findByIdForUpdate(pedidoId)
                : pedidoRepository.findById(pedidoId);
        Pedido pedido = pedidoOpt.orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pedido no encontrado"));
        Usuario operador = validarOperadorAutorizado(operadorOpt, operadorEmail);
        return new PedidoConOperador(pedido, operador);
    }

    private void reintegrarStockInsumo(PedidoItem item, Pedido pedido, Usuario operador, String motivo) {
        InsumoBase insumo = insumoBaseRepository.findByIdForUpdate(item.getInsumoBaseId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Insumo base no encontrado para reintegro de stock"));
        int cantidad = item.getCantidad();
        int nuevoStock = insumo.getStockActual() + cantidad;
        insumo.setStockActual(nuevoStock);
        insumoBaseRepository.save(insumo);

        MovimientoStock movimiento = new MovimientoStock();
        movimiento.setInsumoBase(insumo);
        movimiento.setTipo(TipoMovimientoStock.CANCELACION);
        movimiento.setCantidadDelta(cantidad);
        movimiento.setStockResultante(nuevoStock);
        movimiento.setPedidoId(pedido.getId());
        movimiento.setUsuario(operador);
        movimiento.setMotivo(motivo);
        movimientoStockRepository.save(movimiento);
    }

    private boolean esCancelableEnTaller(Pedido pedido) {
        EstadoPedidoV3 actual = pedido.getEstadoV3();
        if (actual == EstadoPedidoV3.TERMINADO
                || actual == EstadoPedidoV3.ENTREGADO
                || actual == EstadoPedidoV3.PAGADO_DISPONIBLE
                || actual == EstadoPedidoV3.CANCELADO) {
            return false;
        }
        String legacy = pedido.getEstado() != null ? pedido.getEstado().trim().toLowerCase(Locale.ROOT) : "";
        return !"terminado".equals(legacy)
                && !"entregado".equals(legacy)
                && !"pagado_disponible".equals(legacy)
                && !"cancelado".equals(legacy);
    }

    private String resolverMotivoCancelacion(CancelarPedidoTallerRequest request, Pedido pedido) {
        if (request != null && request.motivo() != null && !request.motivo().isBlank()) {
            return request.motivo().trim();
        }
        String referencia = pedido.getCodigo() != null && !pedido.getCodigo().isBlank()
                ? pedido.getCodigo()
                : "#" + pedido.getId();
        return "Cancelación en taller Pedido " + referencia;
    }

    private Optional<Usuario> buscarOperadorOpcional(String operadorEmail) {
        if (operadorEmail == null || operadorEmail.isBlank()) {
            return Optional.empty();
        }
        return usuarioRepository.findByEmail(operadorEmail.trim());
    }

    private Usuario validarOperadorAutorizado(Optional<Usuario> operadorOpt, String operadorEmail) {
        if (operadorEmail == null || operadorEmail.isBlank()) {
            throw error(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        Usuario operador = operadorOpt.orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Operador no autenticado"));
        if (!operador.isActivo()) {
            throw error(HttpStatus.FORBIDDEN, "La cuenta operadora se encuentra deshabilitada");
        }
        if (operador.getRol() != Rol.ADMIN && operador.getRol() != Rol.EMPLEADO) {
            throw error(HttpStatus.FORBIDDEN, "No tenés permisos para operar en taller");
        }
        return operador;
    }

    private EstadoFinancieroTaller resolverEstadoFinanciero(Pedido pedido) {
        BigDecimal total = PedidoAcreditacionSupport.resolverTotal(pedido);
        BigDecimal montoPagado = PedidoAcreditacionSupport.resolverMontoPagado(pedido);
        BigDecimal saldoPendiente = PedidoAcreditacionSupport.resolverSaldoPendiente(pedido);
        boolean habilitadoParaEntrega = saldoPendiente.compareTo(BigDecimal.ZERO) == 0 && pedido.isPagado();
        return new EstadoFinancieroTaller(total, montoPagado, saldoPendiente, habilitadoParaEntrega);
    }

    private TallerPedidoResumenDto mapearResumen(Pedido pedido) {
        EstadoFinancieroTaller financiero = resolverEstadoFinanciero(pedido);
        int cantidadItems = pedido.getItems() != null ? pedido.getItems().size() : 0;

        return new TallerPedidoResumenDto(
                pedido.getId(),
                pedido.getCodigo(),
                pedido.getCanal(),
                pedido.getEstadoV3(),
                pedido.getEstadoFinanciero(),
                resolverClienteNombre(pedido),
                pedido.getFormaEntrega(),
                financiero.total(),
                financiero.montoPagado(),
                financiero.saldoPendiente(),
                pedido.isPagado(),
                financiero.habilitadoParaEntrega(),
                pedido.isRequiereReposicion(),
                pedido.isStockDescontado(),
                cantidadItems,
                pedido.getFechaCreacion(),
                pedido.getFechaInicioProduccion()
        );
    }

    private TallerPedidoDetalleResponse mapearDetalle(Pedido pedido, Usuario operador) {
        boolean esAdmin = operador.getRol() == Rol.ADMIN;
        EstadoFinancieroTaller financiero = resolverEstadoFinanciero(pedido);

        List<TallerItemDetalleDto> itemsDto = pedido.getItems() == null
                ? List.of()
                : pedido.getItems().stream()
                        .map(item -> mapearItemDetalle(item, esAdmin))
                        .toList();

        Cliente cliente = pedido.getCliente();
        return new TallerPedidoDetalleResponse(
                pedido.getId(),
                pedido.getCodigo(),
                pedido.getCanal(),
                pedido.getEstadoV3(),
                pedido.getEstadoFinanciero(),
                cliente != null ? cliente.getId() : null,
                resolverClienteNombre(pedido),
                pedido.getFormaEntrega(),
                pedido.getDireccionEntrega(),
                pedido.getNotas(),
                financiero.total(),
                esAdmin && pedido.getCostoTotal() != null
                        ? PedidoAcreditacionSupport.scale(pedido.getCostoTotal())
                        : null,
                esAdmin && pedido.getGananciaEstimada() != null
                        ? PedidoAcreditacionSupport.scale(pedido.getGananciaEstimada())
                        : null,
                financiero.montoPagado(),
                financiero.saldoPendiente(),
                pedido.isPagado(),
                financiero.habilitadoParaEntrega(),
                pedido.isRequiereReposicion(),
                pedido.isStockDescontado(),
                pedido.getFechaCreacion(),
                pedido.getFechaInicioProduccion(),
                itemsDto
        );
    }

    private TallerItemDetalleDto mapearItemDetalle(PedidoItem item, boolean esAdmin) {
        List<TallerArchivoDto> archivos = archivoRepository.findByPedidoItemId(item.getId()).stream()
                .map(this::mapearArchivo)
                .toList();

        return new TallerItemDetalleDto(
                item.getId(),
                item.getProductoId(),
                item.getNombreProducto(),
                item.getTecnicaAplicada(),
                item.getTalle(),
                item.getColor(),
                item.getCantidad(),
                item.getNotas(),
                PedidoAcreditacionSupport.scale(item.getPrecioUnitarioAplicado()),
                esAdmin && item.getCostoUnitarioAplicado() != null
                        ? PedidoAcreditacionSupport.scale(item.getCostoUnitarioAplicado())
                        : null,
                PedidoAcreditacionSupport.scale(item.getSubtotalDecimal()),
                item.isDescargaHabilitada(),
                archivos
        );
    }

    private TallerArchivoDto mapearArchivo(DetallePedidoArchivo archivo) {
        String storageKey = archivo.getStorageKey();
        String descargaUrl = storageKey != null && !storageKey.isBlank()
                ? DESCARGA_PRIVADA_PREFIX + URLEncoder.encode(storageKey, StandardCharsets.UTF_8)
                : null;
        String previewStorageKey = archivo.getPreviewStorageKey();
        String previewDescargaUrl = previewStorageKey != null && !previewStorageKey.isBlank()
                ? DESCARGA_PRIVADA_PREFIX + URLEncoder.encode(previewStorageKey, StandardCharsets.UTF_8)
                : null;
        return new TallerArchivoDto(
                archivo.getId(),
                archivo.getCara(),
                archivo.getNombreOriginal(),
                archivo.getContentType(),
                archivo.getTamanoBytes(),
                storageKey,
                descargaUrl,
                PedidoAcreditacionSupport.scaleNullable(archivo.getPosXPct()),
                PedidoAcreditacionSupport.scaleNullable(archivo.getPosYPct()),
                PedidoAcreditacionSupport.scaleNullable(archivo.getAnguloGrados()),
                PedidoAcreditacionSupport.scaleNullable(archivo.getAnchoCm()),
                PedidoAcreditacionSupport.scaleNullable(archivo.getAltoCm()),
                archivo.getDpiCalculado(),
                previewStorageKey,
                previewDescargaUrl
        );
    }

    private String resolverClienteNombre(Pedido pedido) {
        return PedidoAcreditacionSupport.resolverClienteNombre(pedido);
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record PedidoConOperador(Pedido pedido, Usuario operador) {
    }

    private record EstadoFinancieroTaller(
            BigDecimal total,
            BigDecimal montoPagado,
            BigDecimal saldoPendiente,
            boolean habilitadoParaEntrega
    ) {
    }
}
