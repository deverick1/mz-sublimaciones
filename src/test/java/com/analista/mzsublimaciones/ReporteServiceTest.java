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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
    @DisplayName("[FIN-02] Genera reporte financiero calculando ingresos, señas y saldos reales")
    void generarReporteFinancieroCalculaTotalesCorrectamente() {
        Pedido pedido1 = new Pedido();
        pedido1.setId(1);
        pedido1.setMonto(10000.0);
        pedido1.setSaldoRestante(5000.0);
        pedido1.setEstado("produccion");

        Pedido pedido2 = new Pedido();
        pedido2.setId(2);
        pedido2.setMonto(8000.0);
        pedido2.setSaldoRestante(0.0);
        pedido2.setPagado(true);
        pedido2.setEstado("terminado");

        Pedido pedidoCancelado = new Pedido();
        pedidoCancelado.setId(3);
        pedidoCancelado.setMonto(20000.0);
        pedidoCancelado.setSaldoRestante(20000.0);
        pedidoCancelado.setEstado("cancelado");

        when(pedidoRepository.findAll()).thenReturn(List.of(pedido1, pedido2, pedidoCancelado));

        Pago pago1 = new Pago();
        pago1.setId(101);
        pago1.setPedido(pedido1);
        pago1.setMonto(5000.0);
        pago1.setMetodo("Mercado Pago");
        pago1.setFecha(LocalDate.now());

        Pago pago2 = new Pago();
        pago2.setId(102);
        pago2.setPedido(pedido2);
        pago2.setMonto(8000.0);
        pago2.setMetodo("Transferencia");
        pago2.setFecha(LocalDate.now().minusDays(2));

        when(pagoRepository.findAll()).thenReturn(List.of(pago1, pago2));

        ReporteFinancieroDto dto = reporteService.generarReporteFinanciero();

        assertNotNull(dto);
        assertEquals(13000.0, dto.totalIngresos());
        assertEquals(5000.0, dto.totalSenias()); // pago1 es sobre un pedido con saldo restante > 0
        assertEquals(5000.0, dto.totalPendiente()); // sólo pedido1 (pedidoCancelado se ignora)
        assertEquals(18000.0, dto.totalFacturado()); // pedido1 + pedido2 (excluyendo cancelado)

        assertEquals(5000.0, dto.cobrosPorMetodo().get("Mercado Pago"));
        assertEquals(8000.0, dto.cobrosPorMetodo().get("Transferencia"));

        assertEquals(7, dto.ventasDiarias().size());
        assertEquals(4, dto.ventasSemanales().size());
        assertEquals(12, dto.ventasMensuales().size());

        // Verificar que el pago de hoy aparece en el último elemento de ventasDiarias
        ReporteFinancieroDto.PeriodoVentaDto hoyDto = dto.ventasDiarias().get(6);
        assertEquals(5000.0, hoyDto.monto());
    }

    @Test
    @DisplayName("[FIN-02] Excluye pedidos cancelados y sesiones web incompletas de los saldos pendientes")
    void ignoraPedidosCanceladosYPendientesPagoEnSaldosPendientes() {
        Pedido cancelado = new Pedido();
        cancelado.setEstado("cancelado");
        cancelado.setSaldoRestante(15000.0);
        cancelado.setMonto(15000.0);

        Pedido abandonoWeb = new Pedido();
        abandonoWeb.setEstado("pendiente_pago");
        abandonoWeb.setSaldoRestante(9000.0);
        abandonoWeb.setMonto(9000.0);

        when(pedidoRepository.findAll()).thenReturn(List.of(cancelado, abandonoWeb));
        when(pagoRepository.findAll()).thenReturn(List.of());

        ReporteFinancieroDto dto = reporteService.generarReporteFinanciero();

        assertEquals(0.0, dto.totalPendiente());
        assertEquals(0.0, dto.totalFacturado());
        assertEquals(0.0, dto.totalIngresos());
    }
}
