package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.MpPagoDetalle;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.MetodoPago;
import com.analista.mzsublimaciones.Model.MovimientoStock;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TipoMovimientoStock;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Servicio transaccional de acreditación idempotente de pagos vía Webhook Mercado Pago,
 * manejo de stock "A Producir" (permitiendo negativos con {@code requiereReposicion})
 * y desbloqueo digital al alcanzar {@code saldoPendiente == 0.00}.
 */
@Service
public class MercadoPagoWebhookService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final PedidoRepository pedidoRepository;
    private final PagoRepository pagoRepository;
    private final ProductoRepository productoRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final MovimientoStockRepository movimientoStockRepository;

    public MercadoPagoWebhookService(
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository
    ) {
        this.pedidoRepository = pedidoRepository;
        this.pagoRepository = pagoRepository;
        this.productoRepository = productoRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.movimientoStockRepository = movimientoStockRepository;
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

        BigDecimal montoPago = scale(pagoDetalle.transactionAmount());
        Pago pago = construirPago(pedido, pagoDetalle, montoPago);
        try {
            pagoRepository.save(pago);
        } catch (DataIntegrityViolationException ex) {
            // Reintento concurrente capturado por restricción UNIQUE(mp_payment_id)
            return;
        }

        BigDecimal totalPedido = resolverTotal(pedido);
        BigDecimal pagadoPrevio = resolverMontoPagado(pedido);
        BigDecimal nuevoPagado = scale(pagadoPrevio.add(montoPago));
        BigDecimal nuevoSaldo = totalPedido.compareTo(BigDecimal.ZERO) > 0
                ? scale(totalPedido.subtract(nuevoPagado).max(BigDecimal.ZERO))
                : ZERO;
        boolean saldado = totalPedido.compareTo(BigDecimal.ZERO) > 0 && nuevoSaldo.compareTo(BigDecimal.ZERO) == 0;

        pedido.setMontoPagado(nuevoPagado);
        pedido.setSaldoPendiente(nuevoSaldo);
        pedido.setSaldoRestante(nuevoSaldo.doubleValue());
        pedido.setPagado(saldado);
        pedido.setEstadoFinanciero(saldado ? Pedido.FINANCIERO_PAGADO : Pedido.FINANCIERO_SENIADO);

        ClasificacionItems clasificacion = clasificarItems(pedido.getItems());

        if (!clasificacion.tieneFisico() && clasificacion.tieneDigital()) {
            if (saldado) {
                pedido.setEstadoV3(EstadoPedidoV3.PAGADO_DISPONIBLE);
                pedido.setEstado("pagado_disponible");
                habilitarDescargasDigitales(pedido.getItems(), clasificacion.productosPorId(), true);
            } else {
                pedido.setEstadoV3(EstadoPedidoV3.SENADO);
                pedido.setEstado("senado");
                habilitarDescargasDigitales(pedido.getItems(), clasificacion.productosPorId(), false);
            }
        } else {
            if (pedido.getEstadoV3() == null
                    || pedido.getEstadoV3() == EstadoPedidoV3.PENDIENTE_SENA
                    || pedido.getEstadoV3() == EstadoPedidoV3.PENDIENTE_PAGO) {
                pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
                pedido.setEstado("confirmado");
            }
            if (!pedido.isStockDescontado()) {
                descontarStockAProducir(pedido, clasificacion.productosPorId());
            }
            if (clasificacion.tieneDigital() && saldado) {
                habilitarDescargasDigitales(pedido.getItems(), clasificacion.productosPorId(), true);
            }
        }

        pedidoRepository.save(pedido);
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
        if (resolverMontoPagado(pedido).compareTo(BigDecimal.ZERO) > 0) {
            return TipoPago.SALDO_RESTANTE;
        }
        BigDecimal total = resolverTotal(pedido);
        if (total.compareTo(BigDecimal.ZERO) > 0 && montoPago.compareTo(total) >= 0) {
            return TipoPago.TOTAL_100;
        }
        return TipoPago.SENA_50;
    }

    private ClasificacionItems clasificarItems(List<PedidoItem> items) {
        boolean tieneFisico = false;
        boolean tieneDigital = false;
        Map<Integer, Producto> productosPorId = new HashMap<>();

        if (items != null) {
            for (PedidoItem item : items) {
                Producto producto = productosPorId.computeIfAbsent(
                        item.getProductoId(),
                        id -> productoRepository.findById(id).orElse(null)
                );
                if (producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK) {
                    tieneDigital = true;
                } else {
                    tieneFisico = true;
                }
            }
        }
        return new ClasificacionItems(tieneFisico, tieneDigital, productosPorId);
    }

    private void habilitarDescargasDigitales(
            List<PedidoItem> items,
            Map<Integer, Producto> productosPorId,
            boolean habilitar
    ) {
        if (items == null) {
            return;
        }
        for (PedidoItem item : items) {
            Producto producto = productosPorId.get(item.getProductoId());
            if (producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK) {
                item.setDescargaHabilitada(habilitar);
            }
        }
    }

    private void descontarStockAProducir(Pedido pedido, Map<Integer, Producto> productosPorId) {
        if (pedido.getItems() != null) {
            for (PedidoItem item : pedido.getItems()) {
                Producto producto = productosPorId.get(item.getProductoId());
                if (producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK) {
                    continue;
                }
                if (item.getInsumoBaseId() == null) {
                    continue;
                }

                InsumoBase insumo = insumoBaseRepository.findByIdForUpdate(item.getInsumoBaseId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "Insumo base vinculado no encontrado"));

                int cantidad = Math.max(0, item.getCantidad());
                int nuevoStock = insumo.getStockActual() - cantidad;
                insumo.setStockActual(nuevoStock);
                insumoBaseRepository.save(insumo);

                if (nuevoStock < 0) {
                    pedido.setRequiereReposicion(true);
                }

                MovimientoStock movimiento = new MovimientoStock();
                movimiento.setInsumoBase(insumo);
                movimiento.setTipo(TipoMovimientoStock.VENTA);
                movimiento.setCantidadDelta(-cantidad);
                movimiento.setStockResultante(nuevoStock);
                movimiento.setPedidoId(pedido.getId());
                movimiento.setMotivo("Venta Checkout Pro " + (pedido.getCodigo() != null ? pedido.getCodigo() : "#" + pedido.getId()));
                movimientoStockRepository.save(movimiento);
            }
        }
        pedido.setStockDescontado(true);
    }

    private BigDecimal resolverTotal(Pedido pedido) {
        if (pedido.getTotalDecimal() != null) {
            return scale(pedido.getTotalDecimal());
        }
        return scale(BigDecimal.valueOf(Math.max(0.0, pedido.getMonto())));
    }

    private BigDecimal resolverMontoPagado(Pedido pedido) {
        if (pedido.getMontoPagado() != null) {
            return scale(pedido.getMontoPagado().max(BigDecimal.ZERO));
        }
        BigDecimal total = resolverTotal(pedido);
        BigDecimal saldo = pedido.getSaldoPendiente() != null
                ? scale(pedido.getSaldoPendiente())
                : scale(BigDecimal.valueOf(Math.max(0.0, pedido.getSaldoRestante())));
        return scale(total.subtract(saldo).max(BigDecimal.ZERO));
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    private record ClasificacionItems(
            boolean tieneFisico,
            boolean tieneDigital,
            Map<Integer, Producto> productosPorId
    ) {
    }
}
