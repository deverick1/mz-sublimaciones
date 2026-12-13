package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.dto.request.CheckoutProItemRequest;
import com.analista.mzsublimaciones.dto.request.ClienteMostradorRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.request.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionItemInterno;
import com.analista.mzsublimaciones.dto.response.PedidoOperativoItemDto;
import com.analista.mzsublimaciones.dto.response.PedidoOperativoResponse;
import com.analista.mzsublimaciones.dto.request.PedidoPresencialRequest;
import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.FormaEntrega;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.model.TipoPago;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Servicio v3.1 de Mostrador Presencial ({@link CanalPedido#PRESENCIAL}) para roles
 * {@link Rol#ADMIN} y {@link Rol#EMPLEADO}. Cotiza en {@link BigDecimal}, exige pago inicial
 * >= 50%, descuenta insumos en modo "A Producir" y oculta costos/ganancias al {@link Rol#EMPLEADO}.
 */
@Service
public class PedidoPresencialService {

    private final PricingEngineService pricingEngineService;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final DetallePedidoArchivoRepository archivoRepository;
    private final PagoRepository pagoRepository;
    private final ProductoRepository productoRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final ApplicationEventPublisher eventPublisher;

    public PedidoPresencialService(
            PricingEngineService pricingEngineService,
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            DetallePedidoArchivoRepository archivoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository
    ) {
        this(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                pagoRepository,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                null
        );
    }

    @Autowired
    public PedidoPresencialService(
            PricingEngineService pricingEngineService,
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            DetallePedidoArchivoRepository archivoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.pricingEngineService = pricingEngineService;
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.pedidoRepository = pedidoRepository;
        this.archivoRepository = archivoRepository;
        this.pagoRepository = pagoRepository;
        this.productoRepository = productoRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public PedidoOperativoResponse registrarPedidoPresencial(PedidoPresencialRequest request, String operadorEmail) {
        validarSolicitudBasica(request);

        Usuario operador = resolverOperadorAutorizado(operadorEmail);
        CotizacionCarritoInterna cotizacion = pricingEngineService.cotizarInterno(
                new CotizacionCarritoRequest(PedidoAcreditacionSupport.toCotizacionItemRequests(request.items()))
        );

        PedidoAcreditacionSupport.validarArchivosDobleCara(request.items(), cotizacion.items());

        BigDecimal total = PedidoAcreditacionSupport.scale(cotizacion.total());
        BigDecimal seniaMinima = PedidoAcreditacionSupport.scale(cotizacion.montoSena50());
        BigDecimal montoAbonado = PedidoAcreditacionSupport.scale(request.montoAbonado());
        if (request.montoAbonado() == null || montoAbonado.compareTo(seniaMinima) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "La seña inicial mínima en mostrador es del 50% del total del pedido");
        }
        if (montoAbonado.compareTo(total) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "El monto abonado no puede superar el total del pedido");
        }

        Cliente cliente = resolverORegistrarCliente(request);
        BigDecimal costoTotal = PedidoAcreditacionSupport.scale(cotizacion.costoTotal());
        BigDecimal gananciaEstimada = PedidoAcreditacionSupport.scale(cotizacion.gananciaEstimada());

        Pedido pedido = construirPedidoBase(request, cliente, cotizacion, total, costoTotal, gananciaEstimada);
        List<ArchivoPendiente> archivosPendientes = new ArrayList<>();
        Set<String> seenStorageKeys = new HashSet<>();

        for (int i = 0; i < cotizacion.items().size(); i++) {
            CotizacionItemInterno itemCot = cotizacion.items().get(i);
            CheckoutProItemRequest itemReq = request.items().get(i);
            PedidoItem itemEntity = PedidoAcreditacionSupport.construirPedidoItem(pedido, itemCot, itemReq);
            pedido.getItems().add(itemEntity);

            if (itemReq.archivos() != null) {
                for (CheckoutArchivoRequest archReq : itemReq.archivos()) {
                    if (archReq != null && seenStorageKeys.add(archReq.storageKey().trim())) {
                        archivosPendientes.add(new ArchivoPendiente(itemEntity, archReq));
                    }
                }
            }
        }

        Pedido pedidoGuardado = pedidoRepository.save(pedido);

        if (!archivosPendientes.isEmpty()) {
            List<DetallePedidoArchivo> entidadesArchivos = archivosPendientes.stream()
                    .map(ap -> PedidoAcreditacionSupport.toDetalleArchivoEntity(ap.item(), ap.request()))
                    .toList();
            archivoRepository.saveAll(entidadesArchivos);
        }

        boolean saldado = montoAbonado.compareTo(total) == 0;
        TipoPago tipoPago = saldado ? TipoPago.TOTAL_100 : TipoPago.SENA_50;

        Pago pago = new Pago();
        pago.setPedido(pedidoGuardado);
        pago.setCliente(cliente);
        pago.setMontoDecimal(montoAbonado);
        pago.setMonto(montoAbonado.doubleValue());
        pago.setMetodo(request.metodoPago().name());
        pago.setTipoPago(tipoPago);
        pago.setCanalRecepcion("Mostrador");
        pago.setReferenciaComprobante(normalizarOpcional(request.referenciaComprobante()));
        pago.setRegistradoPorId(operador.getId());
        pago.setFecha(LocalDate.now());
        pago.setFechaHora(LocalDateTime.now());
        pagoRepository.save(pago);

        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedidoGuardado);
        PedidoAcreditacionSupport.aplicarAcreditacionPago(
                pedidoGuardado,
                montoAbonado,
                total,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                operador,
                "Venta presencial Mostrador"
        );

        pedidoGuardado = pedidoRepository.save(pedidoGuardado);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher,
                pedidoGuardado,
                estadoAnterior,
                pedidoGuardado.getEstadoV3()
        );
        PedidoAcreditacionSupport.publicarNotificacionSiAplica(
                eventPublisher,
                pedidoGuardado,
                TipoNotificacionEmail.PAGO_CONFIRMADO
        );
        return mapearRespuestaPorRol(pedidoGuardado, operador);
    }

    private void validarSolicitudBasica(PedidoPresencialRequest request) {
        if (request == null) {
            throw error(HttpStatus.BAD_REQUEST, "Debés seleccionar un cliente existente o cargar los datos del cliente");
        }
        boolean tieneClienteExistente = request.clienteId() != null && request.clienteId() > 0;
        boolean tieneClienteNuevo = request.clienteNuevo() != null
                && request.clienteNuevo().nombre() != null
                && !request.clienteNuevo().nombre().isBlank();
        if (!tieneClienteExistente && !tieneClienteNuevo) {
            throw error(HttpStatus.BAD_REQUEST, "Debés seleccionar un cliente existente o cargar los datos del cliente");
        }
        if (request.metodoPago() == null) {
            throw error(HttpStatus.BAD_REQUEST, "Debés seleccionar un método de pago válido (EFECTIVO o MERCADO_PAGO)");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El carrito debe contener al menos un ítem");
        }
        if (request.formaEntrega() == FormaEntrega.ENVIO
                && (request.direccionEntrega() == null || request.direccionEntrega().trim().isEmpty())) {
            throw error(HttpStatus.BAD_REQUEST, "La dirección de envío es obligatoria");
        }
        for (CheckoutProItemRequest item : request.items()) {
            if (item == null) {
                throw error(HttpStatus.BAD_REQUEST, "Ítem inválido en el carrito");
            }
            if (item.archivos() != null) {
                for (CheckoutArchivoRequest archivo : item.archivos()) {
                    PedidoAcreditacionSupport.validarClaveArchivoPrivado(
                            archivo != null ? archivo.storageKey() : null,
                            "Clave de archivo de diseño inválida para mostrador"
                    );
                    PedidoAcreditacionSupport.validarClavePreviewOpcional(
                            archivo != null ? archivo.previewStorageKey() : null,
                            "Clave de previsualización de mockup inválida para mostrador"
                    );
                    PedidoAcreditacionSupport.validarGeometriaArchivo(archivo);
                }
            }
        }
    }

    private Usuario resolverOperadorAutorizado(String operadorEmail) {
        if (operadorEmail == null || operadorEmail.isBlank()) {
            throw error(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        Usuario operador = usuarioRepository.findByEmail(operadorEmail.trim())
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Operador no autenticado"));
        if (!operador.isActivo()) {
            throw error(HttpStatus.FORBIDDEN, "La cuenta operadora se encuentra deshabilitada");
        }
        if (operador.getRol() != Rol.ADMIN && operador.getRol() != Rol.EMPLEADO) {
            throw error(HttpStatus.FORBIDDEN, "No tenés permisos para operar en mostrador");
        }
        return operador;
    }

    private Cliente resolverORegistrarCliente(PedidoPresencialRequest request) {
        if (request.clienteId() != null && request.clienteId() > 0) {
            return clienteRepository.findById(request.clienteId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
        }
        ClienteMostradorRequest nuevoReq = request.clienteNuevo();
        Cliente nuevo = new Cliente();
        nuevo.setUsuario(null);
        nuevo.setNombre(nuevoReq.nombre().trim());
        nuevo.setApellido(nuevoReq.apellido() != null ? nuevoReq.apellido().trim() : "");
        nuevo.setTelefono(nuevoReq.telefono() != null ? nuevoReq.telefono().trim() : "");
        nuevo.setEmail(normalizarOpcional(nuevoReq.email()));
        nuevo.setDireccion(nuevoReq.direccion() != null ? nuevoReq.direccion().trim() : "");
        nuevo.setFechaAlta(LocalDate.now());
        return clienteRepository.save(nuevo);
    }

    private Pedido construirPedidoBase(
            PedidoPresencialRequest request,
            Cliente cliente,
            CotizacionCarritoInterna cotizacion,
            BigDecimal total,
            BigDecimal costoTotal,
            BigDecimal gananciaEstimada
    ) {
        Pedido pedido = new Pedido();
        pedido.setCodigo(generarCodigoPresencial());
        pedido.setCliente(cliente);
        pedido.setCanal(CanalPedido.PRESENCIAL);
        pedido.setEstadoV3(EstadoPedidoV3.PENDIENTE_SENA);
        pedido.setEstado("pendiente_pago");
        pedido.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);
        pedido.setPagado(false);
        pedido.setTotalDecimal(total);
        pedido.setCostoTotal(costoTotal);
        pedido.setGananciaEstimada(gananciaEstimada);
        pedido.setMontoPagado(PedidoAcreditacionSupport.ZERO);
        pedido.setSaldoPendiente(total);
        pedido.setMonto(total.doubleValue());
        pedido.setSaldoRestante(total.doubleValue());
        pedido.setRequiereReposicion(false);
        pedido.setStockDescontado(false);
        pedido.setFormaEntrega(resolverFormaEntregaTexto(request.formaEntrega()));
        pedido.setDireccionEntrega(normalizarOpcional(request.direccionEntrega()));
        pedido.setNotas(normalizarOpcional(request.notas()));
        pedido.setEmailContacto(cliente.getEmail());
        pedido.setCantidad(cotizacion.resumenPublico().cantidadTotalUnidades());
        pedido.setDetalle(PedidoAcreditacionSupport.construirDetalleResumen(cotizacion));
        pedido.setFechaCreacion(LocalDateTime.now());
        return pedido;
    }

    private PedidoOperativoResponse mapearRespuestaPorRol(Pedido pedido, Usuario operador) {
        boolean esAdmin = operador.getRol() == Rol.ADMIN;

        List<PedidoOperativoItemDto> itemDtos = pedido.getItems().stream()
                .map(item -> new PedidoOperativoItemDto(
                        item.getId(),
                        item.getProductoId(),
                        item.getNombreProducto(),
                        item.getTecnicaAplicada(),
                        item.getTalle(),
                        item.getColor(),
                        item.getCantidad(),
                        PedidoAcreditacionSupport.scale(item.getPrecioUnitarioAplicado()),
                        esAdmin ? PedidoAcreditacionSupport.scale(item.getCostoUnitarioAplicado()) : null,
                        PedidoAcreditacionSupport.scale(item.getSubtotalDecimal()),
                        item.isDescargaHabilitada()
                ))
                .toList();

        Cliente cliente = pedido.getCliente();
        String clienteNombre = cliente == null
                ? "Mostrador"
                : ((cliente.getNombre() != null ? cliente.getNombre().trim() : "")
                        + " "
                        + (cliente.getApellido() != null ? cliente.getApellido().trim() : "")).trim();

        return new PedidoOperativoResponse(
                pedido.getId(),
                pedido.getCodigo(),
                pedido.getCanal(),
                pedido.getEstadoV3(),
                pedido.getEstadoFinanciero(),
                cliente != null ? cliente.getId() : null,
                clienteNombre.isBlank() ? "Mostrador" : clienteNombre,
                PedidoAcreditacionSupport.scale(pedido.getTotalDecimal()),
                esAdmin ? PedidoAcreditacionSupport.scale(pedido.getCostoTotal()) : null,
                esAdmin ? PedidoAcreditacionSupport.scale(pedido.getGananciaEstimada()) : null,
                PedidoAcreditacionSupport.scale(pedido.getMontoPagado()),
                PedidoAcreditacionSupport.scale(pedido.getSaldoPendiente()),
                pedido.isPagado(),
                pedido.isRequiereReposicion(),
                pedido.isStockDescontado(),
                operador.getId(),
                itemDtos
        );
    }

    private String resolverFormaEntregaTexto(FormaEntrega formaEntrega) {
        if (formaEntrega == null) {
            return "retiro";
        }
        return switch (formaEntrega) {
            case ENVIO -> "envio";
            case DIGITAL -> "digital";
            case RETIRO -> "retiro";
        };
    }

    private String generarCodigoPresencial() {
        String sufijo = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        return "MZ-POS-" + LocalDate.now().getYear() + "-" + sufijo;
    }

    private String normalizarOpcional(String raw) {
        return raw != null && !raw.isBlank() ? raw.trim() : null;
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record ArchivoPendiente(PedidoItem item, CheckoutArchivoRequest request) {
    }
}
