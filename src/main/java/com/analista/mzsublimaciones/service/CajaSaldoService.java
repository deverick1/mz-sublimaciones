package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CobrarSaldoCajaRequest;
import com.analista.mzsublimaciones.dto.response.CobroSaldoResponse;
import com.analista.mzsublimaciones.dto.response.PagoCajaItemDto;
import com.analista.mzsublimaciones.dto.response.ResumenCajaPedidoResponse;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.model.TipoPago;
import com.analista.mzsublimaciones.model.Usuario;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Servicio de Caja de Saldos ({@code RF10}, {@code CU06}) bajo bloqueo pesimista {@code PESSIMISTIC_WRITE}.
 * Permite cobrar señas iniciales o saldos restantes en {@code EFECTIVO} o {@code MERCADO_PAGO},
 * impide sobrepagos y desbloquea entrega física / descargas digitales al llegar a {@code saldoPendiente == 0.00}.
 */
@Service
public class CajaSaldoService {

    private static final BigDecimal HALF = new BigDecimal("0.50");

    private final PedidoRepository pedidoRepository;
    private final PagoRepository pagoRepository;
    private final ProductoRepository productoRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final UsuarioRepository usuarioRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CajaSaldoService(
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            UsuarioRepository usuarioRepository
    ) {
        this(
                pedidoRepository,
                pagoRepository,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository,
                null
        );
    }

    @Autowired
    public CajaSaldoService(
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            UsuarioRepository usuarioRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.pedidoRepository = pedidoRepository;
        this.pagoRepository = pagoRepository;
        this.productoRepository = productoRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.usuarioRepository = usuarioRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CobroSaldoResponse registrarCobroSaldo(CobrarSaldoCajaRequest request, String operadorEmail) {
        if (request == null || request.pedidoId() == null || request.pedidoId() <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "El pedido asociado es obligatorio");
        }

        Usuario operador = resolverOperadorAutorizado(operadorEmail);
        Pedido pedido = pedidoRepository.findByIdForUpdate(request.pedidoId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pedido no encontrado"));

        if (pedido.getEstadoV3() == EstadoPedidoV3.CANCELADO
                || (pedido.getEstado() != null && "cancelado".equalsIgnoreCase(pedido.getEstado().trim()))) {
            throw error(HttpStatus.CONFLICT, "No se pueden registrar cobros sobre un pedido cancelado");
        }

        BigDecimal total = PedidoAcreditacionSupport.resolverTotal(pedido);
        BigDecimal pagadoPrevio = PedidoAcreditacionSupport.resolverMontoPagado(pedido);
        BigDecimal saldoActual = PedidoAcreditacionSupport.resolverSaldoPendiente(pedido);

        if (saldoActual.compareTo(BigDecimal.ZERO) <= 0
                || pedido.isPagado()
                || pedido.getEstadoV3() == EstadoPedidoV3.PAGADO_DISPONIBLE) {
            throw error(HttpStatus.CONFLICT, "El pedido ya se encuentra saldado al 100%");
        }

        if (request.metodo() == null) {
            throw error(HttpStatus.BAD_REQUEST, "Debés seleccionar un método de pago válido (EFECTIVO o MERCADO_PAGO)");
        }
        if (request.monto() == null || request.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "El monto a cobrar debe ser mayor a cero");
        }

        BigDecimal montoCobrado = PedidoAcreditacionSupport.scale(request.monto());
        if (montoCobrado.compareTo(saldoActual) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "El monto ingresado supera el saldo pendiente del pedido");
        }

        boolean esPrimerPago = pagadoPrevio.compareTo(BigDecimal.ZERO) == 0;
        if (esPrimerPago) {
            BigDecimal seniaMinima = total.multiply(HALF).setScale(2, RoundingMode.HALF_UP);
            if (montoCobrado.compareTo(seniaMinima) < 0) {
                throw error(HttpStatus.BAD_REQUEST, "El pago inicial mínimo debe cubrir al menos el 50% del total del pedido");
            }
        }

        BigDecimal nuevoPagado = PedidoAcreditacionSupport.scale(pagadoPrevio.add(montoCobrado));
        TipoPago tipoPago = resolverTipoPago(esPrimerPago, nuevoPagado, total);

        LocalDateTime ahora = LocalDateTime.now();
        String referencia = request.referenciaComprobante() != null && !request.referenciaComprobante().isBlank()
                ? request.referenciaComprobante().trim()
                : null;

        Pago pago = new Pago();
        pago.setPedido(pedido);
        pago.setCliente(pedido.getCliente());
        pago.setMontoDecimal(montoCobrado);
        pago.setMonto(montoCobrado.doubleValue());
        pago.setMetodo(request.metodo().name());
        pago.setTipoPago(tipoPago);
        pago.setCanalRecepcion("Caja");
        pago.setReferenciaComprobante(referencia);
        pago.setRegistradoPorId(operador.getId());
        pago.setFecha(ahora.toLocalDate());
        pago.setFechaHora(ahora);
        Pago pagoGuardado = pagoRepository.save(pago);

        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);
        PedidoAcreditacionSupport.ResultadoAcreditacion resultado = PedidoAcreditacionSupport.aplicarAcreditacionPago(
                pedido,
                nuevoPagado,
                total,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                operador,
                "Venta Caja"
        );
        pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher,
                pedido,
                estadoAnterior,
                pedido.getEstadoV3()
        );
        PedidoAcreditacionSupport.publicarNotificacionSiAplica(
                eventPublisher,
                pedido,
                TipoNotificacionEmail.PAGO_CONFIRMADO
        );

        return new CobroSaldoResponse(
                pagoGuardado.getId(),
                pedido.getId(),
                pedido.getCodigo(),
                pedido.getEstadoV3(),
                pedido.getEstadoFinanciero(),
                total,
                montoCobrado,
                PedidoAcreditacionSupport.scale(pedido.getMontoPagado()),
                PedidoAcreditacionSupport.scale(pedido.getSaldoPendiente()),
                resultado.saldado(),
                resultado.descargasHabilitadas(),
                resultado.saldado(),
                request.metodo(),
                tipoPago,
                operador.getId(),
                operador.getNombre(),
                referencia,
                pagoGuardado.getFechaHora() != null ? pagoGuardado.getFechaHora() : ahora
        );
    }

    @Transactional(readOnly = true)
    public ResumenCajaPedidoResponse obtenerResumenCajaPedido(Integer pedidoId) {
        if (pedidoId == null) {
            throw error(HttpStatus.NOT_FOUND, "Pedido no encontrado");
        }
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pedido no encontrado"));

        BigDecimal total = PedidoAcreditacionSupport.resolverTotal(pedido);
        BigDecimal pagado = PedidoAcreditacionSupport.resolverMontoPagado(pedido);
        BigDecimal saldo = PedidoAcreditacionSupport.resolverSaldoPendiente(pedido);
        boolean saldado = saldo.compareTo(BigDecimal.ZERO) == 0 && total.compareTo(BigDecimal.ZERO) > 0;

        List<PagoCajaItemDto> pagosDto = pagoRepository.findByPedidoId(pedidoId).stream()
                .sorted(Comparator.comparing(
                        Pago::getFechaHora,
                        Comparator.nullsLast(Comparator.naturalOrder())
                ).thenComparingInt(Pago::getId))
                .map(p -> new PagoCajaItemDto(
                        p.getId(),
                        p.getMontoDecimal() != null
                                ? PedidoAcreditacionSupport.scale(p.getMontoDecimal())
                                : PedidoAcreditacionSupport.scale(BigDecimal.valueOf(Math.max(0.0, p.getMonto()))),
                        p.getMetodo(),
                        p.getTipoPago(),
                        p.getCanalRecepcion(),
                        p.getReferenciaComprobante(),
                        p.getRegistradoPorId(),
                        p.getFechaHora()
                ))
                .toList();

        return new ResumenCajaPedidoResponse(
                pedido.getId(),
                pedido.getCodigo(),
                pedido.getEstadoV3(),
                pedido.getEstadoFinanciero(),
                total,
                pagado,
                saldo,
                saldado || pedido.isPagado(),
                saldado || pedido.isPagado(),
                pagosDto
        );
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
            throw error(HttpStatus.FORBIDDEN, "No tenés permisos para operar en caja");
        }
        return operador;
    }

    private TipoPago resolverTipoPago(boolean esPrimerPago, BigDecimal nuevoPagado, BigDecimal total) {
        if (!esPrimerPago) {
            return TipoPago.SALDO_RESTANTE;
        }
        return nuevoPagado.compareTo(total) >= 0 ? TipoPago.TOTAL_100 : TipoPago.SENA_50;
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
