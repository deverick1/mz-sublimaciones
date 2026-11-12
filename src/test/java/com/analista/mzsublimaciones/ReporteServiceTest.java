package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.ReporteFinancieroDto;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Service.ReporteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link ReporteService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01 to CA-03 and Business Rules RN-01 to RN-05 of [FIN-02].
 */
class ReporteServiceTest {

    private PagoRepository pagoRepository;
    private PedidoRepository pedidoRepository;
    private ReporteService reporteService;

    @BeforeEach
    void setUp() {
        pagoRepository = mock(PagoRepository.class);
        pedidoRepository = mock(PedidoRepository.class);
        reporteService = new ReporteService(pagoRepository, pedidoRepository);
    }

    @Test
    @DisplayName("CA-01/CA-02/CA-03/RN-01: Calcula ingresos, señas, saldos, métodos y series temporales con pedidos activos")
    void shouldCalculateFinancialTotalsAndTimeSeries_whenActiveOrdersAndPaymentsExist() {
        // ARRANGE
        Pedido pedidoActivo = crearPedido(1, 10000.0, 5000.0, "produccion", false);
        Pedido pedidoTerminado = crearPedido(2, 8000.0, 0.0, "terminado", true);
        Pedido pedidoCancelado = crearPedido(3, 20000.0, 20000.0, "cancelado", false);
        when(pedidoRepository.findAll()).thenReturn(List.of(pedidoActivo, pedidoTerminado, pedidoCancelado));

        Pago pagoSenia = crearPago(101, pedidoActivo, 5000.0, "Mercado Pago", LocalDate.now());
        Pago pagoTotal = crearPago(102, pedidoTerminado, 8000.0, "Transferencia", LocalDate.now().minusDays(2));
        when(pagoRepository.findAll()).thenReturn(List.of(pagoSenia, pagoTotal));

        // ACT
        ReporteFinancieroDto dto = reporteService.generarReporteFinanciero();

        // ASSERT
        assertNotNull(dto);
        assertEquals(13000.0, dto.totalIngresos());
        assertEquals(5000.0, dto.totalSenias());
        assertEquals(5000.0, dto.totalPendiente());
        assertEquals(18000.0, dto.totalFacturado());
        assertEquals(5000.0, dto.cobrosPorMetodo().get("Mercado Pago"));
        assertEquals(8000.0, dto.cobrosPorMetodo().get("Transferencia"));
        assertEquals(7, dto.ventasDiarias().size());
        assertEquals(4, dto.ventasSemanales().size());
        assertEquals(12, dto.ventasMensuales().size());
        assertEquals(5000.0, dto.ventasDiarias().get(6).monto());
    }

    @Test
    @DisplayName("RN-02: Excluye pedidos cancelados y sesiones web en pendiente_pago de los saldos pendientes y facturados")
    void shouldExcludeCancelledAndUnpaidWebOrders_whenCalculatingPendingAndBilledTotals() {
        // ARRANGE
        Pedido cancelado = crearPedido(10, 15000.0, 15000.0, "cancelado", false);
        Pedido abandonoWeb = crearPedido(11, 9000.0, 9000.0, "pendiente_pago", false);
        when(pedidoRepository.findAll()).thenReturn(List.of(cancelado, abandonoWeb));
        when(pagoRepository.findAll()).thenReturn(List.of());

        // ACT
        ReporteFinancieroDto dto = reporteService.generarReporteFinanciero();

        // ASSERT
        assertNotNull(dto);
        assertEquals(0.0, dto.totalPendiente());
        assertEquals(0.0, dto.totalFacturado());
        assertEquals(0.0, dto.totalIngresos());
    }

    @Test
    @DisplayName("RN-05: Retorna indicadores en cero, mapa vacío y series inicializadas cuando no hay movimientos")
    void shouldReturnZeroedIndicatorsAndEmptyMethodMap_whenNoOrdersOrPaymentsExist() {
        // ARRANGE
        when(pedidoRepository.findAll()).thenReturn(List.of());
        when(pagoRepository.findAll()).thenReturn(List.of());

        // ACT
        ReporteFinancieroDto dto = reporteService.generarReporteFinanciero();

        // ASSERT
        assertNotNull(dto);
        assertEquals(0.0, dto.totalIngresos());
        assertEquals(0.0, dto.totalSenias());
        assertEquals(0.0, dto.totalPendiente());
        assertEquals(0.0, dto.totalFacturado());
        assertTrue(dto.cobrosPorMetodo().isEmpty());
        assertEquals(7, dto.ventasDiarias().size());
        assertEquals(4, dto.ventasSemanales().size());
        assertEquals(12, dto.ventasMensuales().size());
    }

    @ParameterizedTest(name = "RN-03: Método inválido ''{0}'' se clasifica como Otro")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("RN-03: Clasifica bajo categoría 'Otro' cuando el método de pago es nulo o en blanco")
    void shouldGroupPaymentUnderOtherCategory_whenPaymentMethodIsNullOrBlank(String invalidMethod) {
        // ARRANGE
        Pedido pedido = crearPedido(20, 3500.0, 0.0, "terminado", true);
        Pago pago = crearPago(200, pedido, 3500.0, invalidMethod, LocalDate.now());
        when(pedidoRepository.findAll()).thenReturn(List.of(pedido));
        when(pagoRepository.findAll()).thenReturn(List.of(pago));

        // ACT
        ReporteFinancieroDto dto = reporteService.generarReporteFinanciero();

        // ASSERT
        assertNotNull(dto);
        assertEquals(1, dto.cobrosPorMetodo().size());
        assertEquals(3500.0, dto.cobrosPorMetodo().get("Otro"));
    }

    private Pedido crearPedido(int id, double monto, double saldoRestante, String estado, boolean pagado) {
        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setMonto(monto);
        pedido.setSaldoRestante(saldoRestante);
        pedido.setEstado(estado);
        pedido.setPagado(pagado);
        return pedido;
    }

    private Pago crearPago(int id, Pedido pedido, double monto, String metodo, LocalDate fecha) {
        Pago pago = new Pago();
        pago.setId(id);
        pago.setPedido(pedido);
        pago.setMonto(monto);
        pago.setMetodo(metodo);
        pago.setFecha(fecha);
        return pago;
    }
}
