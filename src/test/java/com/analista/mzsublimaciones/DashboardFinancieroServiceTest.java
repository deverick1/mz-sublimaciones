package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.AlertasStockResponse;
import com.analista.mzsublimaciones.Dto.CentroAlertasStockDto;
import com.analista.mzsublimaciones.Dto.DashboardAdminResponse;
import com.analista.mzsublimaciones.Dto.DesgloseCanalDto;
import com.analista.mzsublimaciones.Dto.DesgloseMetricaDto;
import com.analista.mzsublimaciones.Dto.InsumoBaseResponse;
import com.analista.mzsublimaciones.Dto.ReporteGananciasResponse;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Repository.NotificacionEmailRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Service.DashboardFinancieroService;
import com.analista.mzsublimaciones.Service.InsumoBaseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link DashboardFinancieroService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-03, CA-04, CA-05 and Business Rules RN-02 to RN-05 of [M08].
 */
@ExtendWith(MockitoExtension.class)
class DashboardFinancieroServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private InsumoBaseService insumoBaseService;

    @Mock
    private NotificacionEmailRepository notificacionEmailRepository;

    private DashboardFinancieroService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardFinancieroService(
                pedidoRepository,
                pagoRepository,
                insumoBaseService,
                notificacionEmailRepository
        );
    }

    @Test
    @DisplayName("CA-03/CA-04/RN-02: Calcula ganancia neta real en BigDecimal y desgloses por técnica, canal y método")
    void shouldCalculateRealNetProfitAndBreakdownsInBigDecimal_whenActiveOrdersExist() {
        // ARRANGE
        Pedido pedidoWeb = crearPedidoV3(
                800,
                "MZ-WEB-800",
                CanalPedido.WEB,
                EstadoPedidoV3.EN_PRODUCCION,
                "30000.00",
                "18000.00",
                "30000.00",
                "0.00",
                true,
                false,
                LocalDateTime.of(2026, 11, 18, 10, 0)
        );
        pedidoWeb.setItems(List.of(
                crearItem(pedidoWeb, TecnicaEstampado.SUBLIMACION, 1, "15000.00", "9000.00", "15000.00"),
                crearItem(pedidoWeb, TecnicaEstampado.SUBLIMACION, 1, "15000.00", "9000.00", "15000.00")
        ));

        Pedido pedidoPresencial = crearPedidoV3(
                801,
                "MZ-POS-801",
                CanalPedido.PRESENCIAL,
                EstadoPedidoV3.ENTREGADO,
                "49000.00",
                "35000.00",
                "24500.00",
                "24500.00",
                false,
                true,
                LocalDateTime.of(2026, 11, 19, 14, 0)
        );
        pedidoPresencial.setItems(List.of(
                crearItem(pedidoPresencial, TecnicaEstampado.DTF, 1, "49000.00", "35000.00", "49000.00")
        ));

        Pago pagoEfectivo = crearPago(1, pedidoWeb, "30000.00", "EFECTIVO", LocalDateTime.of(2026, 11, 18, 10, 5));
        Pago pagoMp = crearPago(2, pedidoPresencial, "24500.00", "MERCADO_PAGO", LocalDateTime.of(2026, 11, 19, 14, 5));

        when(pedidoRepository.findAll()).thenReturn(List.of(pedidoWeb, pedidoPresencial));
        when(pagoRepository.findAll()).thenReturn(List.of(pagoEfectivo, pagoMp));
        when(insumoBaseService.obtenerAlertas()).thenReturn(new AlertasStockResponse(List.of(), List.of()));
        when(notificacionEmailRepository.countByEstado(EstadoNotificacionEmail.ERROR)).thenReturn(1L);
        when(notificacionEmailRepository.countByEstado(EstadoNotificacionEmail.PENDIENTE)).thenReturn(2L);

        // ACT
        DashboardAdminResponse dashboard = dashboardService.obtenerDashboard(null, null);
        ReporteGananciasResponse reporte = dashboardService.obtenerReporteGanancias(null, null);

        // ASSERT
        assertNotNull(dashboard);
        assertEquals(new BigDecimal("79000.00"), dashboard.resumenFinanciero().totalFacturado());
        assertEquals(new BigDecimal("53000.00"), dashboard.resumenFinanciero().totalCostoInsumos());
        assertEquals(new BigDecimal("26000.00"), dashboard.resumenFinanciero().gananciaNetaReal());
        assertEquals(new BigDecimal("32.91"), dashboard.resumenFinanciero().margenPorcentual());
        assertEquals(new BigDecimal("54500.00"), dashboard.resumenFinanciero().totalCobrado());
        assertEquals(new BigDecimal("24500.00"), dashboard.resumenFinanciero().totalSaldoPendiente());
        assertEquals(2, dashboard.resumenFinanciero().cantidadPedidosActivos());

        assertEquals(new BigDecimal("30000.00"), dashboard.cobrosPorMetodo().get("EFECTIVO"));
        assertEquals(new BigDecimal("24500.00"), dashboard.cobrosPorMetodo().get("MERCADO_PAGO"));
        assertEquals(1L, dashboard.operativo().pedidosRequierenReposicion());
        assertEquals(1L, dashboard.operativo().notificacionesError());
        assertEquals(2L, dashboard.operativo().notificacionesPendientes());

        DesgloseMetricaDto dtf = reporte.desglosePorTecnica().stream()
                .filter(d -> "DTF".equals(d.clave()))
                .findFirst()
                .orElseThrow();
        assertEquals(1, dtf.cantidadUnidades());
        assertEquals(new BigDecimal("49000.00"), dtf.facturado());
        assertEquals(new BigDecimal("35000.00"), dtf.costo());
        assertEquals(new BigDecimal("14000.00"), dtf.gananciaNeta());

        DesgloseMetricaDto sublimacion = reporte.desglosePorTecnica().stream()
                .filter(d -> "SUBLIMACION".equals(d.clave()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, sublimacion.cantidadUnidades());
        assertEquals(new BigDecimal("30000.00"), sublimacion.facturado());
        assertEquals(new BigDecimal("18000.00"), sublimacion.costo());
        assertEquals(new BigDecimal("12000.00"), sublimacion.gananciaNeta());

        DesgloseCanalDto canalWeb = reporte.desglosePorCanal().stream()
                .filter(c -> "WEB".equals(c.canal()))
                .findFirst()
                .orElseThrow();
        assertEquals(1, canalWeb.cantidadPedidos());
        assertEquals(new BigDecimal("12000.00"), canalWeb.gananciaNeta());
        assertEquals(2, reporte.pedidos().size());
    }

    @Test
    @DisplayName("RN-03: Prioriza snapshots inmutables costoUnitarioAplicado de PedidoItem sobre costoTotal de cabecera")
    void shouldUseImmutableItemSnapshotsOverOrderHeaderCost_whenItemSnapshotsExist() {
        // ARRANGE
        Pedido pedido = crearPedidoV3(
                802,
                "MZ-WEB-802",
                CanalPedido.WEB,
                EstadoPedidoV3.CONFIRMADO,
                "22000.00",
                "99999.00",
                "11000.00",
                "11000.00",
                false,
                false,
                LocalDateTime.of(2026, 11, 19, 11, 0)
        );
        pedido.setItems(List.of(
                crearItem(pedido, TecnicaEstampado.SUBLIMACION, 2, "11000.00", "8542.00", "22000.00")
        ));

        when(pedidoRepository.findAll()).thenReturn(List.of(pedido));
        when(pagoRepository.findAll()).thenReturn(List.of());

        // ACT
        ReporteGananciasResponse reporte = dashboardService.obtenerReporteGanancias(null, null);

        // ASSERT
        assertEquals(new BigDecimal("22000.00"), reporte.resumen().totalFacturado());
        assertEquals(new BigDecimal("17084.00"), reporte.resumen().totalCostoInsumos());
        assertEquals(new BigDecimal("4916.00"), reporte.resumen().gananciaNetaReal());
        assertEquals(new BigDecimal("17084.00"), reporte.pedidos().get(0).costoTotal());
    }

    @Test
    @DisplayName("RN-05: Excluye pedidos CANCELADO, PENDIENTE_PAGO y PENDIENTE_SENA del resumen financiero")
    void shouldExcludeCancelledAndUnpaidOrders_whenComputingFinancialSummary() {
        // ARRANGE
        Pedido cancelado = crearPedidoV3(810, "MZ-CAN-1", CanalPedido.WEB, EstadoPedidoV3.CANCELADO,
                "20000.00", "10000.00", "0.00", "20000.00", false, false, LocalDateTime.of(2026, 11, 19, 9, 0));
        Pedido impagoWeb = crearPedidoV3(811, "MZ-PEN-1", CanalPedido.WEB, EstadoPedidoV3.PENDIENTE_PAGO,
                "15000.00", "8000.00", "0.00", "15000.00", false, false, LocalDateTime.of(2026, 11, 19, 9, 5));
        Pedido sinSena = crearPedidoV3(812, "MZ-PEN-2", CanalPedido.WEB, EstadoPedidoV3.PENDIENTE_SENA,
                "10000.00", "5000.00", "0.00", "10000.00", false, false, LocalDateTime.of(2026, 11, 19, 9, 10));
        Pedido confirmado = crearPedidoV3(813, "MZ-OK-1", CanalPedido.WEB, EstadoPedidoV3.CONFIRMADO,
                "11000.00", "8542.00", "5500.00", "5500.00", false, false, LocalDateTime.of(2026, 11, 19, 9, 15));

        when(pedidoRepository.findAll()).thenReturn(List.of(cancelado, impagoWeb, sinSena, confirmado));
        when(pagoRepository.findAll()).thenReturn(List.of());

        // ACT
        ReporteGananciasResponse reporte = dashboardService.obtenerReporteGanancias(null, null);

        // ASSERT
        assertEquals(1, reporte.resumen().cantidadPedidosActivos());
        assertEquals(new BigDecimal("11000.00"), reporte.resumen().totalFacturado());
        assertEquals(new BigDecimal("8542.00"), reporte.resumen().totalCostoInsumos());
        assertEquals(new BigDecimal("2458.00"), reporte.resumen().gananciaNetaReal());
        assertEquals(new BigDecimal("5500.00"), reporte.resumen().totalSaldoPendiente());
    }

    @Test
    @DisplayName("CA-03: Filtra pedidos y pagos inclusivamente por rango desde y hasta")
    void shouldFilterOrdersAndPaymentsByDateRange_whenDesdeAndHastaProvided() {
        // ARRANGE
        Pedido antiguo = crearPedidoV3(820, "MZ-OLD", CanalPedido.WEB, EstadoPedidoV3.ENTREGADO,
                "5000.00", "3000.00", "5000.00", "0.00", true, false, LocalDateTime.of(2026, 11, 10, 12, 0));
        Pedido enRango = crearPedidoV3(821, "MZ-IN", CanalPedido.PRESENCIAL, EstadoPedidoV3.CONFIRMADO,
                "12000.00", "7000.00", "6000.00", "6000.00", false, false, LocalDateTime.of(2026, 11, 20, 15, 30));

        Pago pagoAntiguo = crearPago(10, antiguo, "5000.00", "MERCADO_PAGO", LocalDateTime.of(2026, 11, 10, 12, 5));
        Pago pagoEnRango = crearPago(11, enRango, "6000.00", "EFECTIVO", LocalDateTime.of(2026, 11, 20, 15, 35));

        when(pedidoRepository.findAll()).thenReturn(List.of(antiguo, enRango));
        when(pagoRepository.findAll()).thenReturn(List.of(pagoAntiguo, pagoEnRango));

        // ACT
        ReporteGananciasResponse reporte = dashboardService.obtenerReporteGanancias(
                LocalDate.of(2026, 11, 15),
                LocalDate.of(2026, 11, 21)
        );

        // ASSERT
        assertEquals(1, reporte.resumen().cantidadPedidosActivos());
        assertEquals(new BigDecimal("12000.00"), reporte.resumen().totalFacturado());
        assertEquals(new BigDecimal("7000.00"), reporte.resumen().totalCostoInsumos());
        assertEquals(new BigDecimal("5000.00"), reporte.resumen().gananciaNetaReal());
        assertEquals(new BigDecimal("6000.00"), reporte.resumen().totalCobrado());
    }

    @Test
    @DisplayName("CA-03: Rechaza rango inválido con 400 BAD_REQUEST cuando desde es posterior a hasta")
    void shouldRejectInvalidDateRangeWithBadRequest_whenDesdeIsAfterHasta() {
        // ARRANGE
        LocalDate desde = LocalDate.of(2026, 11, 22);
        LocalDate hasta = LocalDate.of(2026, 11, 20);

        // ACT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> dashboardService.obtenerDashboard(desde, hasta));

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("La fecha 'desde' no puede ser posterior a 'hasta'", ex.getReason());
    }

    @Test
    @DisplayName("CA-03: Retorna totales 0.00 y desgloses vacíos cuando no hay pedidos ni pagos")
    void shouldReturnZeroMetrics_whenNoOrdersOrPaymentsExist() {
        // ARRANGE
        when(pedidoRepository.findAll()).thenReturn(List.of());
        when(pagoRepository.findAll()).thenReturn(List.of());
        when(insumoBaseService.obtenerAlertas()).thenReturn(new AlertasStockResponse(List.of(), List.of()));
        when(notificacionEmailRepository.countByEstado(EstadoNotificacionEmail.ERROR)).thenReturn(0L);
        when(notificacionEmailRepository.countByEstado(EstadoNotificacionEmail.PENDIENTE)).thenReturn(0L);

        // ACT
        DashboardAdminResponse dashboard = dashboardService.obtenerDashboard(null, null);

        // ASSERT
        assertEquals(new BigDecimal("0.00"), dashboard.resumenFinanciero().totalFacturado());
        assertEquals(new BigDecimal("0.00"), dashboard.resumenFinanciero().totalCostoInsumos());
        assertEquals(new BigDecimal("0.00"), dashboard.resumenFinanciero().gananciaNetaReal());
        assertEquals(new BigDecimal("0.00"), dashboard.resumenFinanciero().margenPorcentual());
        assertEquals(new BigDecimal("0.00"), dashboard.resumenFinanciero().totalCobrado());
        assertEquals(new BigDecimal("0.00"), dashboard.resumenFinanciero().totalSaldoPendiente());
        assertTrue(dashboard.desglosePorTecnica().isEmpty());
        assertTrue(dashboard.desglosePorCanal().isEmpty());
        assertTrue(dashboard.cobrosPorMetodo().isEmpty());
    }

    @Test
    @DisplayName("CA-05: Consolida alertas de stock negativo, bajo mínimo y pedidos activos A Producir")
    void shouldBuildUnifiedAlertsCenterAndOperationalCounters_whenAlertsExist() {
        // ARRANGE
        InsumoBaseResponse negativo = new InsumoBaseResponse(
                10L, "Remera Spum Blanca", CategoriaInsumo.TEXTIL_SUBLIMACION,
                "M", "Blanco", -3, 5, new BigDecimal("5000.00"), false, true
        );
        InsumoBaseResponse bajoMinimo = new InsumoBaseResponse(
                11L, "Rollo DTF 60cm", CategoriaInsumo.CONSUMIBLE,
                null, null, 2, 5, new BigDecimal("23000.00"), true, true
        );
        when(insumoBaseService.obtenerAlertas())
                .thenReturn(new AlertasStockResponse(List.of(negativo), List.of(bajoMinimo)));

        Pedido pedidoAProducir = crearPedidoV3(900, "MZ-PROD-900", CanalPedido.WEB, EstadoPedidoV3.EN_PRODUCCION,
                "15000.00", "8000.00", "7500.00", "7500.00", false, true, LocalDateTime.of(2026, 11, 20, 8, 0));
        Pedido pedidoCancelado = crearPedidoV3(901, "MZ-CAN-901", CanalPedido.WEB, EstadoPedidoV3.CANCELADO,
                "15000.00", "8000.00", "0.00", "15000.00", false, true, LocalDateTime.of(2026, 11, 20, 8, 30));

        when(pedidoRepository.findAll()).thenReturn(List.of(pedidoAProducir, pedidoCancelado));

        // ACT
        CentroAlertasStockDto alertas = dashboardService.obtenerCentroAlertas();

        // ASSERT
        assertEquals(1, alertas.insumosStockNegativo().size());
        assertEquals(1, alertas.insumosBajoMinimo().size());
        assertEquals(1, alertas.pedidosAProducir().size());
        assertEquals(900, alertas.pedidosAProducir().get(0).pedidoId());
        assertEquals("MZ-PROD-900", alertas.pedidosAProducir().get(0).codigo());
        assertEquals(EstadoPedidoV3.EN_PRODUCCION, alertas.pedidosAProducir().get(0).estadoV3());
    }

    private Pedido crearPedidoV3(
            int id,
            String codigo,
            CanalPedido canal,
            EstadoPedidoV3 estadoV3,
            String total,
            String costo,
            String pagado,
            String saldo,
            boolean isPagado,
            boolean requiereReposicion,
            LocalDateTime fechaCreacion
    ) {
        Cliente cliente = new Cliente();
        cliente.setId(50 + id);
        cliente.setNombre("Cliente");
        cliente.setApellido(String.valueOf(id));

        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setCodigo(codigo);
        pedido.setCliente(cliente);
        pedido.setCanal(canal);
        pedido.setEstadoV3(estadoV3);
        pedido.setTotalDecimal(new BigDecimal(total));
        pedido.setCostoTotal(new BigDecimal(costo));
        pedido.setMontoPagado(new BigDecimal(pagado));
        pedido.setSaldoPendiente(new BigDecimal(saldo));
        pedido.setPagado(isPagado);
        pedido.setRequiereReposicion(requiereReposicion);
        pedido.setFechaCreacion(fechaCreacion);
        return pedido;
    }

    private PedidoItem crearItem(
            Pedido pedido,
            TecnicaEstampado tecnica,
            int cantidad,
            String precioUnitario,
            String costoUnitario,
            String subtotal
    ) {
        PedidoItem item = new PedidoItem();
        item.setPedido(pedido);
        item.setTecnicaAplicada(tecnica);
        item.setCantidad(cantidad);
        item.setPrecioUnitarioAplicado(new BigDecimal(precioUnitario));
        item.setCostoUnitarioAplicado(new BigDecimal(costoUnitario));
        item.setSubtotalDecimal(new BigDecimal(subtotal));
        return item;
    }

    private Pago crearPago(int id, Pedido pedido, String monto, String metodo, LocalDateTime fechaHora) {
        Pago pago = new Pago();
        pago.setId(id);
        pago.setPedido(pedido);
        pago.setMontoDecimal(new BigDecimal(monto));
        pago.setMonto(Double.parseDouble(monto));
        pago.setMetodo(metodo);
        pago.setFechaHora(fechaHora);
        pago.setFecha(fechaHora.toLocalDate());
        return pago;
    }
}
