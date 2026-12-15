package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.dto.request.CheckoutProItemRequest;
import com.analista.mzsublimaciones.dto.request.CheckoutProRequest;
import com.analista.mzsublimaciones.dto.response.CheckoutProResponse;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.request.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionItemInterno;
import com.analista.mzsublimaciones.dto.response.MpPreferenciaCreada;
import com.analista.mzsublimaciones.dto.request.MpPreferenciaRequest;
import com.analista.mzsublimaciones.dto.response.SaldoPreferenciaResponse;
import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.FormaEntrega;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.TipoPago;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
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
 * Orquestador v3.1 del checkout web con Mercado Pago Checkout Pro.
 * Soporta elección libre {@link TipoPago#SENA_50} / {@link TipoPago#TOTAL_100} en todas las modalidades,
 * persiste snapshots contables {@link BigDecimal} y archivos por cara, y delega pago de saldo restante.
 */
@Service
public class CheckoutProService {

    private final PricingEngineService pricingEngineService;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final DetallePedidoArchivoRepository archivoRepository;
    private final MercadoPagoCheckoutProClient mpClient;
    private final MobileReturnUrlValidator mobileReturnUrlValidator;

    public CheckoutProService(
            PricingEngineService pricingEngineService,
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            DetallePedidoArchivoRepository archivoRepository,
            MercadoPagoCheckoutProClient mpClient
    ) {
        this(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                mpClient,
                new MobileReturnUrlValidator(false)
        );
    }

    @Autowired
    public CheckoutProService(
            PricingEngineService pricingEngineService,
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            DetallePedidoArchivoRepository archivoRepository,
            MercadoPagoCheckoutProClient mpClient,
            MobileReturnUrlValidator mobileReturnUrlValidator
    ) {
        this.pricingEngineService = pricingEngineService;
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.pedidoRepository = pedidoRepository;
        this.archivoRepository = archivoRepository;
        this.mpClient = mpClient;
        this.mobileReturnUrlValidator = mobileReturnUrlValidator != null
                ? mobileReturnUrlValidator
                : new MobileReturnUrlValidator(false);
    }

    @Transactional
    public CheckoutProResponse iniciarCheckoutWeb(CheckoutProRequest request, String usuarioEmail) {
        validarSolicitudInicial(request);

        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        Cliente cliente = obtenerOCrearCliente(usuario);

        CotizacionCarritoInterna cotizacion = pricingEngineService.cotizarInterno(
                new CotizacionCarritoRequest(PedidoAcreditacionSupport.toCotizacionItemRequests(request.items()))
        );

        PedidoAcreditacionSupport.validarArchivosDobleCara(request.items(), cotizacion.items());

        boolean esDigitalPuro = cotizacion.items().stream()
                .allMatch(it -> it.publico().tipoProducto() == TipoProducto.DIGITAL_PACK);
        if (esDigitalPuro && request.tipoPago() != TipoPago.TOTAL_100) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "Los packs digitales requieren abonar el 100% del total para habilitar la descarga."
            );
        }
        EstadoPedidoV3 estadoInicial = esDigitalPuro
                ? EstadoPedidoV3.PENDIENTE_PAGO
                : EstadoPedidoV3.PENDIENTE_SENA;

        BigDecimal total = PedidoAcreditacionSupport.scale(cotizacion.total());
        BigDecimal costoTotal = PedidoAcreditacionSupport.scale(cotizacion.costoTotal());
        BigDecimal gananciaEstimada = PedidoAcreditacionSupport.scale(cotizacion.gananciaEstimada());
        BigDecimal montoACobrar = request.tipoPago() == TipoPago.SENA_50
                ? PedidoAcreditacionSupport.scale(cotizacion.montoSena50())
                : total;

        Pedido pedido = construirPedidoInicial(
                request,
                usuario,
                cliente,
                cotizacion,
                estadoInicial,
                esDigitalPuro,
                total,
                costoTotal,
                gananciaEstimada
        );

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

        String validatedMobileReturnUrl = validarRetornoMovilOpcional(request.mobileReturnUrl());

        String tituloPreferencia = construirTituloPreferencia(pedidoGuardado, request.tipoPago());
        MpPreferenciaCreada preferencia = mpClient.crearPreferencia(new MpPreferenciaRequest(
                pedidoGuardado.getId(),
                pedidoGuardado.getCodigo(),
                tituloPreferencia,
                montoACobrar,
                request.tipoPago(),
                resolverNombreCompleto(usuario, cliente),
                usuario.getEmail(),
                validatedMobileReturnUrl
        ));

        pedidoGuardado.setMpPreferenceId(preferencia.preferenceId());
        pedidoGuardado = pedidoRepository.save(pedidoGuardado);

        return new CheckoutProResponse(
                pedidoGuardado.getId(),
                pedidoGuardado.getCodigo(),
                pedidoGuardado.getEstadoV3(),
                total,
                montoACobrar,
                request.tipoPago(),
                preferencia.preferenceId(),
                preferencia.initPoint()
        );
    }

    @Transactional
    public SaldoPreferenciaResponse generarPreferenciaSaldoRestante(Integer pedidoId, String usuarioEmail) {
        return generarPreferenciaSaldoRestante(pedidoId, usuarioEmail, null);
    }

    @Transactional
    public SaldoPreferenciaResponse generarPreferenciaSaldoRestante(
            Integer pedidoId,
            String usuarioEmail,
            String mobileReturnUrl
    ) {
        String validatedMobileReturnUrl = validarRetornoMovilOpcional(mobileReturnUrl);
        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        if (pedidoId == null) {
            throw error(HttpStatus.NOT_FOUND, "Pedido no encontrado");
        }

        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pedido no encontrado"));

        if (usuario.getRol() != Rol.ADMIN) {
            validarPropiedadAntiIdor(pedido, usuario);
        }

        if (pedido.getEstadoV3() == EstadoPedidoV3.CANCELADO
                || (pedido.getEstado() != null && "cancelado".equalsIgnoreCase(pedido.getEstado().trim()))) {
            throw error(HttpStatus.CONFLICT,
                    "No se puede generar preferencia de saldo sobre un pedido cancelado o sin pago inicial");
        }

        BigDecimal saldo = resolverSaldoPendiente(pedido);
        BigDecimal pagado = resolverMontoPagado(pedido);
        if (saldo.compareTo(BigDecimal.ZERO) <= 0
                || pedido.isPagado()
                || pedido.getEstadoV3() == EstadoPedidoV3.PAGADO_DISPONIBLE) {
            throw error(HttpStatus.CONFLICT, "El pedido ya se encuentra saldado al 100%");
        }

        if (pagado.compareTo(BigDecimal.ZERO) <= 0
                || pedido.getEstadoV3() == EstadoPedidoV3.PENDIENTE_PAGO
                || pedido.getEstadoV3() == EstadoPedidoV3.PENDIENTE_SENA) {
            throw error(HttpStatus.CONFLICT,
                    "No se puede generar preferencia de saldo sobre un pedido cancelado o sin pago inicial");
        }

        Cliente cliente = pedido.getCliente();
        String payerEmail = cliente != null && cliente.getEmail() != null && !cliente.getEmail().isBlank()
                ? cliente.getEmail()
                : usuario.getEmail();
        MpPreferenciaCreada preferencia = mpClient.crearPreferencia(new MpPreferenciaRequest(
                pedido.getId(),
                pedido.getCodigo(),
                "Saldo restante Pedido " + (pedido.getCodigo() != null ? pedido.getCodigo() : "#" + pedido.getId()),
                saldo,
                TipoPago.SALDO_RESTANTE,
                resolverNombreCompleto(usuario, cliente),
                payerEmail,
                validatedMobileReturnUrl
        ));

        pedido.setMpPreferenceId(preferencia.preferenceId());
        pedidoRepository.save(pedido);

        return new SaldoPreferenciaResponse(
                pedido.getId(),
                pedido.getCodigo(),
                saldo,
                preferencia.preferenceId(),
                preferencia.initPoint()
        );
    }

    private void validarSolicitudInicial(CheckoutProRequest request) {
        if (request == null || request.tipoPago() == null || request.tipoPago() == TipoPago.SALDO_RESTANTE) {
            throw error(HttpStatus.BAD_REQUEST, "En el checkout inicial debés elegir Seña 50% o Total 100%");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El carrito debe contener al menos un ítem");
        }
        if (request.formaEntrega() == FormaEntrega.ENVIO
                && (request.direccionEntrega() == null || request.direccionEntrega().trim().isEmpty())) {
            throw error(HttpStatus.BAD_REQUEST, "La dirección de envío es obligatoria");
        }
        validarRetornoMovilOpcional(request.mobileReturnUrl());
        for (CheckoutProItemRequest item : request.items()) {
            if (item == null) {
                throw error(HttpStatus.BAD_REQUEST, "Ítem inválido en el carrito");
            }
            if (item.archivos() != null) {
                for (CheckoutArchivoRequest archivo : item.archivos()) {
                    PedidoAcreditacionSupport.validarClaveArchivoPrivado(
                            archivo != null ? archivo.storageKey() : null,
                            "Clave de archivo de diseño inválida para checkout"
                    );
                    PedidoAcreditacionSupport.validarClavePreviewOpcional(
                            archivo != null ? archivo.previewStorageKey() : null,
                            "Clave de previsualización de mockup inválida para checkout"
                    );
                    PedidoAcreditacionSupport.validarGeometriaArchivo(archivo);
                }
            }
        }
    }

    private Pedido construirPedidoInicial(
            CheckoutProRequest request,
            Usuario usuario,
            Cliente cliente,
            CotizacionCarritoInterna cotizacion,
            EstadoPedidoV3 estadoInicial,
            boolean esDigitalPuro,
            BigDecimal total,
            BigDecimal costoTotal,
            BigDecimal gananciaEstimada
    ) {
        Pedido pedido = new Pedido();
        pedido.setCodigo(generarCodigoPedido());
        pedido.setCliente(cliente);
        pedido.setCanal(CanalPedido.WEB);
        pedido.setEstadoV3(estadoInicial);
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
        pedido.setFormaEntrega(resolverFormaEntregaTexto(request.formaEntrega(), esDigitalPuro));
        pedido.setDireccionEntrega(!esDigitalPuro && request.direccionEntrega() != null && !request.direccionEntrega().isBlank()
                ? request.direccionEntrega().trim()
                : null);
        pedido.setNotas(request.notas() != null && !request.notas().isBlank() ? request.notas().trim() : null);
        pedido.setEmailContacto(usuario.getEmail());
        pedido.setCantidad(cotizacion.resumenPublico().cantidadTotalUnidades());
        pedido.setDetalle(PedidoAcreditacionSupport.construirDetalleResumen(cotizacion));
        pedido.setFechaCreacion(LocalDateTime.now());
        return pedido;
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

    private Cliente obtenerOCrearCliente(Usuario usuario) {
        return clienteRepository.findByUsuarioId(usuario.getId())
                .or(() -> clienteRepository.findByEmailIgnoreCase(usuario.getEmail())
                        .map(existente -> {
                            if (existente.getUsuario() == null) {
                                existente.setUsuario(usuario);
                                return clienteRepository.save(existente);
                            }
                            return existente;
                        }))
                .orElseGet(() -> {
                    Cliente nuevo = new Cliente();
                    nuevo.setUsuario(usuario);
                    nuevo.setNombre(usuario.getNombre() != null ? usuario.getNombre() : "");
                    nuevo.setApellido("");
                    nuevo.setTelefono(usuario.getTelefono() != null ? usuario.getTelefono() : "");
                    nuevo.setDireccion("");
                    nuevo.setEmail(usuario.getEmail());
                    nuevo.setFechaAlta(LocalDate.now());
                    return clienteRepository.save(nuevo);
                });
    }

    private void validarPropiedadAntiIdor(Pedido pedido, Usuario usuario) {
        if (pedido.getCliente() == null) {
            throw error(HttpStatus.FORBIDDEN, "No tenés permiso para operar sobre este pedido");
        }
        Cliente propietario = pedido.getCliente();
        if (propietario.getUsuario() != null) {
            if (!propietario.getUsuario().getId().equals(usuario.getId())) {
                throw error(HttpStatus.FORBIDDEN, "No tenés permiso para operar sobre este pedido");
            }
            return;
        }
        if (propietario.getEmail() == null || !propietario.getEmail().equalsIgnoreCase(usuario.getEmail())) {
            throw error(HttpStatus.FORBIDDEN, "No tenés permiso para operar sobre este pedido");
        }
    }

    private BigDecimal resolverSaldoPendiente(Pedido pedido) {
        return PedidoAcreditacionSupport.resolverSaldoPendiente(pedido);
    }

    private BigDecimal resolverMontoPagado(Pedido pedido) {
        return PedidoAcreditacionSupport.resolverMontoPagado(pedido);
    }

    private String resolverFormaEntregaTexto(FormaEntrega formaEntrega, boolean esDigitalPuro) {
        if (esDigitalPuro) {
            return "digital";
        }
        if (formaEntrega == null) {
            return "retiro";
        }
        return switch (formaEntrega) {
            case ENVIO -> "envio";
            case DIGITAL -> "digital";
            case RETIRO -> "retiro";
        };
    }

    private String construirTituloPreferencia(Pedido pedido, TipoPago tipoPago) {
        String label = tipoPago == TipoPago.SENA_50 ? "Seña 50%" : "Pago 100%";
        return "MZ Sublimaciones " + pedido.getCodigo() + " (" + label + ")";
    }

    private String resolverNombreCompleto(Usuario usuario, Cliente cliente) {
        if (cliente != null && cliente.getNombre() != null && !cliente.getNombre().isBlank()) {
            String apellido = cliente.getApellido() != null ? cliente.getApellido().trim() : "";
            return (cliente.getNombre().trim() + " " + apellido).trim();
        }
        return usuario.getNombre() != null ? usuario.getNombre() : "Cliente MZ";
    }

    private String generarCodigoPedido() {
        String sufijo = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        return "MZ-" + LocalDate.now().getYear() + "-" + sufijo;
    }

    private String validarRetornoMovilOpcional(String mobileReturnUrl) {
        if (mobileReturnUrl == null || mobileReturnUrl.isBlank()) {
            return null;
        }
        return mobileReturnUrlValidator.validarYNormalizar(mobileReturnUrl);
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record ArchivoPendiente(PedidoItem item, CheckoutArchivoRequest request) {
    }
}
