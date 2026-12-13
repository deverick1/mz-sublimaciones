package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.MpPagoDetalle;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.MetodoPago;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.model.TipoPago;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Servicio transaccional de acreditación idempotente de pagos vía Webhook Mercado Pago,
 * manejo de stock "A Producir" (permitiendo negativos con {@code requiereReposicion})
 * y desbloqueo digital al alcanzar {@code saldoPendiente == 0.00}.
 */
@Service
public class MercadoPagoWebhookService {

    private final PedidoRepository pedidoRepository;
    private final PagoRepository pagoRepository;
    private final ProductoRepository productoRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final ApplicationEventPublisher eventPublisher;

    public MercadoPagoWebhookService(
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository
    ) {
        this(
                pedidoRepository,
                pagoRepository,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                null
        );
    }

    @Autowired
    public MercadoPagoWebhookService(
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.pedidoRepository = pedidoRepository;
        this.pagoRepository = pagoRepository;
        this.productoRepository = productoRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void procesarNotificacionPago(MpPagoDetalle pagoDetalle) {
        if (pagoDetalle == null
                || pagoDetalle.status() == null
                || !"approved".equalsIgnoreCase(pagoDetalle.status().trim())) {
            return;
        }

        if (pagoDetalle.mpPaymentId() == null || pagoDetalle.mpPaymentId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "La notificación aprobada de Mercado Pago no incluye ID de pago.");
        }

        Pedido pedido = resolverPedidoBloqueado(pagoDetalle);

        if (pagoRepository.existsByMpPaymentId(pagoDetalle.mpPaymentId().trim())) {
            return;
        }

        BigDecimal montoPago = PedidoAcreditacionSupport.scale(pagoDetalle.transactionAmount());
        Pago pago = construirPago(pedido, pagoDetalle, montoPago);
        try {
            pagoRepository.save(pago);
        } catch (DataIntegrityViolationException ex) {
            // Reintento concurrente capturado por restricción UNIQUE(mp_payment_id)
            return;
        }

        BigDecimal totalPedido = PedidoAcreditacionSupport.resolverTotal(pedido);
        BigDecimal pagadoPrevio = PedidoAcreditacionSupport.resolverMontoPagado(pedido);
        BigDecimal nuevoPagado = PedidoAcreditacionSupport.scale(pagadoPrevio.add(montoPago));

        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);
        PedidoAcreditacionSupport.aplicarAcreditacionPago(
                pedido,
                nuevoPagado,
                totalPedido,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                null,
                "Venta Checkout Pro"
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
    }

    private Pedido resolverPedidoBloqueado(MpPagoDetalle pagoDetalle) {
        Integer pedidoId = pagoDetalle.metadataPedidoId();
        if (pedidoId == null && pagoDetalle.externalReference() != null && !pagoDetalle.externalReference().isBlank()) {
            try {
                pedidoId = Integer.parseInt(pagoDetalle.externalReference().trim());
            } catch (NumberFormatException ignored) {
                return pedidoRepository.findByCodigoForUpdate(pagoDetalle.externalReference().trim())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado"));
            }
        }
        if (pedidoId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El pago de Mercado Pago no contiene referencia de pedido.");
        }
        return pedidoRepository.findByIdForUpdate(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado"));
    }

    private Pago construirPago(Pedido pedido, MpPagoDetalle detalle, BigDecimal montoPago) {
        Pago pago = new Pago();
        pago.setPedido(pedido);
        pago.setCliente(pedido.getCliente());
        pago.setMontoDecimal(montoPago);
        pago.setMonto(montoPago.doubleValue());
        pago.setMetodo(MetodoPago.MERCADO_PAGO.name());
        pago.setTipoPago(detalle.metadataTipoPago() != null
                ? detalle.metadataTipoPago()
                : inferirTipoPago(pedido, montoPago));
        pago.setCanalRecepcion("Mercado Pago");
        pago.setReferenciaComprobante(detalle.mpPaymentId().trim());
        pago.setMpPaymentId(detalle.mpPaymentId().trim());
        pago.setFecha(LocalDate.now());
        pago.setFechaHora(LocalDateTime.now());
        return pago;
    }

    private TipoPago inferirTipoPago(Pedido pedido, BigDecimal montoPago) {
        if (PedidoAcreditacionSupport.resolverMontoPagado(pedido).compareTo(BigDecimal.ZERO) > 0) {
            return TipoPago.SALDO_RESTANTE;
        }
        BigDecimal total = PedidoAcreditacionSupport.resolverTotal(pedido);
        if (total.compareTo(BigDecimal.ZERO) > 0 && montoPago.compareTo(total) >= 0) {
            return TipoPago.TOTAL_100;
        }
        return TipoPago.SENA_50;
    }
}
