package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.AlertaPedidoReposicionDto;
import com.analista.mzsublimaciones.dto.response.AlertasStockResponse;
import com.analista.mzsublimaciones.dto.response.CentroAlertasStockDto;
import com.analista.mzsublimaciones.dto.response.DashboardAdminResponse;
import com.analista.mzsublimaciones.dto.response.DesgloseCanalDto;
import com.analista.mzsublimaciones.dto.response.DesgloseMetricaDto;
import com.analista.mzsublimaciones.dto.response.PedidoRentabilidadDto;
import com.analista.mzsublimaciones.dto.response.ReporteGananciasResponse;
import com.analista.mzsublimaciones.dto.response.ResumenFinancieroV3Dto;
import com.analista.mzsublimaciones.dto.response.ResumenOperativoTallerDto;
import com.analista.mzsublimaciones.model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.repository.NotificacionEmailRepository;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Servicio analítico exclusivo para {@code ADMIN} ({@code RF12}, {@code RF11}, {@code RNF04}):
 * calcula ventas, costos desde snapshots inmutables de {@link PedidoItem}/{@link Pedido},
 * ganancia neta real ({@code total - costoTotal}) y margen en {@link BigDecimal}, además de
 * consolidar alertas de stock negativo, bajo mínimo y pedidos {@code "A Producir"}.
 */
@Service
public class DashboardFinancieroService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO = PedidoAcreditacionSupport.ZERO;

    private final PedidoRepository pedidoRepository;
    private final PagoRepository pagoRepository;
    private final InsumoBaseService insumoBaseService;
    private final NotificacionEmailRepository notificacionEmailRepository;

    public DashboardFinancieroService(
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository,
            InsumoBaseService insumoBaseService,
            NotificacionEmailRepository notificacionEmailRepository
    ) {
        this.pedidoRepository = pedidoRepository;
        this.pagoRepository = pagoRepository;
        this.insumoBaseService = insumoBaseService;
        this.notificacionEmailRepository = notificacionEmailRepository;
    }

    @Transactional(readOnly = true)
    public DashboardAdminResponse obtenerDashboard(LocalDate desde, LocalDate hasta) {
        validarRangoFechas(desde, hasta);
        ContextoFinanciero ctx = construirContextoFinanciero(desde, hasta);
        ResumenOperativoTallerDto operativo = construirResumenOperativo(ctx.todosPedidos());
        CentroAlertasStockDto alertasStock = construirCentroAlertas(ctx.todosPedidos());

        return new DashboardAdminResponse(
                desde,
                hasta,
                ctx.resumen(),
                ctx.desglosePorTecnica(),
                ctx.desglosePorCanal(),
                ctx.cobrosPorMetodo(),
                operativo,
                alertasStock
        );
    }

    @Transactional(readOnly = true)
    public ReporteGananciasResponse obtenerReporteGanancias(LocalDate desde, LocalDate hasta) {
        validarRangoFechas(desde, hasta);
        ContextoFinanciero ctx = construirContextoFinanciero(desde, hasta);

        return new ReporteGananciasResponse(
                desde,
                hasta,
                ctx.resumen(),
                ctx.desglosePorTecnica(),
                ctx.desglosePorCanal(),
                ctx.pedidosRentabilidad()
        );
    }

    @Transactional(readOnly = true)
    public CentroAlertasStockDto obtenerCentroAlertas() {
        return construirCentroAlertas(pedidoRepository.findAll());
    }

    private void validarRangoFechas(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fecha 'desde' no puede ser posterior a 'hasta'"
            );
        }
    }

    private ContextoFinanciero construirContextoFinanciero(LocalDate desde, LocalDate hasta) {
        List<Pedido> todosPedidos = pedidoRepository.findAll();
        List<Pago> todosPagos = pagoRepository.findAll();

        BigDecimal totalFacturado = ZERO;
        BigDecimal totalCostoInsumos = ZERO;
        BigDecimal totalSaldoPendiente = ZERO;
        int cantidadPedidosActivos = 0;

        Map<String, AcumuladorTecnica> porTecnica = new TreeMap<>();
        Map<String, AcumuladorCanal> porCanal = new TreeMap<>();
        List<PedidoRentabilidadDto> pedidosRentabilidad = new ArrayList<>();

        List<Pedido> pedidosActivosOrdenados = todosPedidos.stream()
                .filter(p -> p != null && esPedidoActivoFinanciero(p) && estaEnRangoPedido(p, desde, hasta))
                .sorted(Comparator.comparing(
                                Pedido::getFechaCreacion,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Pedido::getId, Comparator.reverseOrder()))
                .toList();

        for (Pedido pedido : pedidosActivosOrdenados) {
            BigDecimal totalPedido = PedidoAcreditacionSupport.resolverTotal(pedido);
            BigDecimal costoPedido = calcularCostoDesdeSnapshots(pedido);
            BigDecimal gananciaPedido = scale(totalPedido.subtract(costoPedido));
            BigDecimal pagadoPedido = PedidoAcreditacionSupport.resolverMontoPagado(pedido);
            BigDecimal saldoPedido = PedidoAcreditacionSupport.resolverSaldoPendiente(pedido);

            totalFacturado = scale(totalFacturado.add(totalPedido));
            totalCostoInsumos = scale(totalCostoInsumos.add(costoPedido));
            totalSaldoPendiente = scale(totalSaldoPendiente.add(saldoPedido));
            cantidadPedidosActivos++;

            String canalClave = pedido.getCanal() != null ? pedido.getCanal().name() : "SIN_CANAL";
            AcumuladorCanal acumCanal = porCanal.computeIfAbsent(canalClave, k -> new AcumuladorCanal());
            acumCanal.agregar(totalPedido, costoPedido, gananciaPedido);

            acumularPorTecnica(pedido, porTecnica);

            pedidosRentabilidad.add(new PedidoRentabilidadDto(
                    pedido.getId(),
                    pedido.getCodigo(),
                    pedido.getCanal(),
                    pedido.getEstadoV3(),
                    resolverClienteNombre(pedido),
                    totalPedido,
                    costoPedido,
                    gananciaPedido,
                    pagadoPedido,
                    saldoPedido,
                    pedido.getFechaCreacion()
            ));
        }

        BigDecimal totalCobrado = ZERO;
        Map<String, BigDecimal> cobrosPorMetodo = new TreeMap<>();
        for (Pago pago : todosPagos) {
            if (pago == null || !estaEnRangoPago(pago, desde, hasta)) {
                continue;
            }
            BigDecimal montoPago = resolverMontoPago(pago);
            totalCobrado = scale(totalCobrado.add(montoPago));
            String metodo = pago.getMetodo() != null && !pago.getMetodo().isBlank()
                    ? pago.getMetodo().trim()
                    : "OTRO";
            cobrosPorMetodo.merge(metodo, montoPago, (a, b) -> scale(a.add(b)));
        }

        BigDecimal gananciaNetaReal = scale(totalFacturado.subtract(totalCostoInsumos));
        BigDecimal margenPorcentual = totalFacturado.compareTo(BigDecimal.ZERO) > 0
                ? gananciaNetaReal.multiply(ONE_HUNDRED).divide(totalFacturado, 2, RoundingMode.HALF_UP)
                : ZERO;

        ResumenFinancieroV3Dto resumen = new ResumenFinancieroV3Dto(
                totalFacturado,
                totalCostoInsumos,
                gananciaNetaReal,
                margenPorcentual,
                totalCobrado,
                totalSaldoPendiente,
                cantidadPedidosActivos
        );

        List<DesgloseMetricaDto> desglosePorTecnica = porTecnica.entrySet().stream()
                .map(e -> e.getValue().toDto(e.getKey()))
                .toList();
        List<DesgloseCanalDto> desglosePorCanal = porCanal.entrySet().stream()
                .map(e -> e.getValue().toDto(e.getKey()))
                .toList();

        return new ContextoFinanciero(
                todosPedidos,
                resumen,
                desglosePorTecnica,
                desglosePorCanal,
                cobrosPorMetodo,
                pedidosRentabilidad
        );
    }

    private BigDecimal calcularCostoDesdeSnapshots(Pedido pedido) {
        if (pedido.getItems() != null && !pedido.getItems().isEmpty()) {
            BigDecimal sumaItems = ZERO;
            boolean haySnapshotItem = false;
            for (PedidoItem item : pedido.getItems()) {
                if (item != null && item.getCostoUnitarioAplicado() != null) {
                    haySnapshotItem = true;
                    BigDecimal costoItem = scale(item.getCostoUnitarioAplicado())
                            .multiply(BigDecimal.valueOf(Math.max(0, item.getCantidad())));
                    sumaItems = scale(sumaItems.add(costoItem));
                }
            }
            if (haySnapshotItem) {
                return sumaItems;
            }
        }
        return pedido.getCostoTotal() != null ? scale(pedido.getCostoTotal()) : ZERO;
    }

    private void acumularPorTecnica(Pedido pedido, Map<String, AcumuladorTecnica> porTecnica) {
        if (pedido.getItems() == null) {
            return;
        }
        for (PedidoItem item : pedido.getItems()) {
            if (item == null) {
                continue;
            }
            String clave = item.getTecnicaAplicada() != null ? item.getTecnicaAplicada().name() : "NONE";
            int unidades = Math.max(0, item.getCantidad());
            BigDecimal facturado = resolverSubtotalItem(item, unidades);
            BigDecimal costo = item.getCostoUnitarioAplicado() != null
                    ? scale(scale(item.getCostoUnitarioAplicado()).multiply(BigDecimal.valueOf(unidades)))
                    : ZERO;
            BigDecimal ganancia = scale(facturado.subtract(costo));

            porTecnica.computeIfAbsent(clave, k -> new AcumuladorTecnica())
                    .agregar(unidades, facturado, costo, ganancia);
        }
    }

    private BigDecimal resolverSubtotalItem(PedidoItem item, int unidades) {
        if (item.getSubtotalDecimal() != null) {
            return scale(item.getSubtotalDecimal());
        }
        if (item.getPrecioUnitarioAplicado() != null) {
            return scale(scale(item.getPrecioUnitarioAplicado()).multiply(BigDecimal.valueOf(unidades)));
        }
        return scale(BigDecimal.valueOf(Math.max(0.0, item.getPrecioUnitario())).multiply(BigDecimal.valueOf(unidades)));
    }

    private BigDecimal resolverMontoPago(Pago pago) {
        if (pago.getMontoDecimal() != null) {
            return scale(pago.getMontoDecimal().max(BigDecimal.ZERO));
        }
        return scale(BigDecimal.valueOf(Math.max(0.0, pago.getMonto())));
    }

    private ResumenOperativoTallerDto construirResumenOperativo(List<Pedido> todosPedidos) {
        Map<String, Long> pedidosPorEstado = new TreeMap<>();
        long requierenReposicion = 0L;

        for (Pedido pedido : todosPedidos) {
            if (pedido == null) {
                continue;
            }
            String estadoClave = resolverEstadoOperativoClave(pedido);
            pedidosPorEstado.merge(estadoClave, 1L, Long::sum);
            if (esPedidoActivoFinanciero(pedido) && pedido.isRequiereReposicion()) {
                requierenReposicion++;
            }
        }

        long notifError = notificacionEmailRepository.countByEstado(EstadoNotificacionEmail.ERROR);
        long notifPendientes = notificacionEmailRepository.countByEstado(EstadoNotificacionEmail.PENDIENTE);
        return new ResumenOperativoTallerDto(pedidosPorEstado, requierenReposicion, notifError, notifPendientes);
    }

    private CentroAlertasStockDto construirCentroAlertas(List<Pedido> todosPedidos) {
        AlertasStockResponse alertasInsumos = insumoBaseService.obtenerAlertas();
        List<AlertaPedidoReposicionDto> pedidosAProducir = todosPedidos.stream()
                .filter(p -> p != null && esPedidoActivoFinanciero(p) && p.isRequiereReposicion())
                .sorted(Comparator.comparing(
                                Pedido::getFechaCreacion,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparingInt(Pedido::getId))
                .map(p -> new AlertaPedidoReposicionDto(
                        p.getId(),
                        p.getCodigo(),
                        p.getEstadoV3(),
                        resolverClienteNombre(p),
                        p.getFechaCreacion()
                ))
                .toList();

        return new CentroAlertasStockDto(
                alertasInsumos.requierenReposicion(),
                alertasInsumos.bajoMinimo(),
                pedidosAProducir
        );
    }

    private boolean esPedidoActivoFinanciero(Pedido pedido) {
        EstadoPedidoV3 v3 = pedido.getEstadoV3();
        if (v3 != null) {
            return v3 != EstadoPedidoV3.CANCELADO
                    && v3 != EstadoPedidoV3.PENDIENTE_PAGO
                    && v3 != EstadoPedidoV3.PENDIENTE_SENA;
        }
        String legacy = pedido.getEstado() != null ? pedido.getEstado().trim().toLowerCase(Locale.ROOT) : "";
        return !"cancelado".equals(legacy)
                && !"pendiente_pago".equals(legacy)
                && !"pendiente_sena".equals(legacy);
    }

    private boolean estaEnRangoPedido(Pedido pedido, LocalDate desde, LocalDate hasta) {
        if (desde == null && hasta == null) {
            return true;
        }
        LocalDate fecha = pedido.getFechaCreacion() != null
                ? pedido.getFechaCreacion().toLocalDate()
                : pedido.getFechaEntrega();
        return dentroDeRango(fecha, desde, hasta);
    }

    private boolean estaEnRangoPago(Pago pago, LocalDate desde, LocalDate hasta) {
        if (desde == null && hasta == null) {
            return true;
        }
        LocalDate fecha = pago.getFecha() != null
                ? pago.getFecha()
                : (pago.getFechaHora() != null ? pago.getFechaHora().toLocalDate() : null);
        return dentroDeRango(fecha, desde, hasta);
    }

    private boolean dentroDeRango(LocalDate fecha, LocalDate desde, LocalDate hasta) {
        if (fecha == null) {
            return false;
        }
        if (desde != null && fecha.isBefore(desde)) {
            return false;
        }
        return hasta == null || !fecha.isAfter(hasta);
    }

    private String resolverEstadoOperativoClave(Pedido pedido) {
        if (pedido.getEstadoV3() != null) {
            return pedido.getEstadoV3().name();
        }
        if (pedido.getEstado() != null && !pedido.getEstado().isBlank()) {
            return pedido.getEstado().trim().toUpperCase(Locale.ROOT);
        }
        return "SIN_ESTADO";
    }

    private String resolverClienteNombre(Pedido pedido) {
        return PedidoAcreditacionSupport.resolverClienteNombre(pedido);
    }

    private static BigDecimal scale(BigDecimal valor) {
        return PedidoAcreditacionSupport.scale(valor);
    }

    private static final class AcumuladorTecnica {
        private int cantidadUnidades = 0;
        private BigDecimal facturado = ZERO;
        private BigDecimal costo = ZERO;
        private BigDecimal ganancia = ZERO;

        private void agregar(int unidades, BigDecimal f, BigDecimal c, BigDecimal g) {
            this.cantidadUnidades += unidades;
            this.facturado = scale(this.facturado.add(f));
            this.costo = scale(this.costo.add(c));
            this.ganancia = scale(this.ganancia.add(g));
        }

        private DesgloseMetricaDto toDto(String clave) {
            return new DesgloseMetricaDto(clave, cantidadUnidades, facturado, costo, ganancia);
        }
    }

    private static final class AcumuladorCanal {
        private int cantidadPedidos = 0;
        private BigDecimal facturado = ZERO;
        private BigDecimal costo = ZERO;
        private BigDecimal ganancia = ZERO;

        private void agregar(BigDecimal f, BigDecimal c, BigDecimal g) {
            this.cantidadPedidos++;
            this.facturado = scale(this.facturado.add(f));
            this.costo = scale(this.costo.add(c));
            this.ganancia = scale(this.ganancia.add(g));
        }

        private DesgloseCanalDto toDto(String canal) {
            return new DesgloseCanalDto(canal, cantidadPedidos, facturado, costo, ganancia);
        }
    }

    private record ContextoFinanciero(
            List<Pedido> todosPedidos,
            ResumenFinancieroV3Dto resumen,
            List<DesgloseMetricaDto> desglosePorTecnica,
            List<DesgloseCanalDto> desglosePorCanal,
            Map<String, BigDecimal> cobrosPorMetodo,
            List<PedidoRentabilidadDto> pedidosRentabilidad
    ) {
    }
}
