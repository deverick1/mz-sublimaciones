package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.MpPagoDetalle;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.MovimientoStock;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoMovimientoStock;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.MercadoPagoWebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link MercadoPagoWebhookService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-05, CA-06, RNF03 and Business Rules RN-03, RN-04 of [M05].
 */
@ExtendWith(MockitoExtension.class)
class MercadoPagoWebhookServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private InsumoBaseRepository insumoBaseRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    private MercadoPagoWebhookService webhookService;

    @BeforeEach
    void setUp() {
        webhookService = new MercadoPagoWebhookService(
                pedidoRepository,
                pagoRepository,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository
        );
    }

    @Test
    @DisplayName("CA-05 / RNF03: Idempotencia ante mismo mp_payment_id acredita Pago y descuenta InsumoBase una sola vez")
    void shouldBeIdempotentAndNeverDuplicatePaymentOrStockDiscount_whenSameMpPaymentIdArrivesTwice() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Producto remera = crearProducto(10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Modal Blanca M", 10, 3);
        Pedido pedido = crearPedido(200, cliente, EstadoPedidoV3.PENDIENTE_SENA, new BigDecimal("30000.00"));
        PedidoItem item = crearItem(pedido, 10, 80L, 3, new BigDecimal("10000.00"));
        pedido.setItems(List.of(item));

        MpPagoDetalle pagoDetalle = new MpPagoDetalle(
                "MP-PAY-555",
                "approved",
                "accredited",
                new BigDecimal("15000.00"),
                "200",
                200,
                TipoPago.SENA_50
        );

        when(pedidoRepository.findByIdForUpdate(200)).thenReturn(Optional.of(pedido));
        when(pagoRepository.existsByMpPaymentId("MP-PAY-555")).thenReturn(false, true);
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));

        // ACT
        webhookService.procesarNotificacionPago(pagoDetalle);
        webhookService.procesarNotificacionPago(pagoDetalle);

        // ASSERT
        ArgumentCaptor<Pago> pagoCaptor = ArgumentCaptor.forClass(Pago.class);
        verify(pagoRepository, times(1)).save(pagoCaptor.capture());
        Pago pagoGuardado = pagoCaptor.getValue();
        assertEquals("MP-PAY-555", pagoGuardado.getMpPaymentId());
        assertEquals(new BigDecimal("15000.00"), pagoGuardado.getMontoDecimal());
        assertEquals(TipoPago.SENA_50, pagoGuardado.getTipoPago());

        assertEquals(EstadoPedidoV3.CONFIRMADO, pedido.getEstadoV3());
        assertEquals(new BigDecimal("15000.00"), pedido.getMontoPagado());
        assertEquals(new BigDecimal("15000.00"), pedido.getSaldoPendiente());
        assertFalse(pedido.isPagado());
        assertTrue(pedido.isStockDescontado());
        assertFalse(pedido.isRequiereReposicion());
        assertEquals(7, insumo.getStockActual());

        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository, times(1)).save(movCaptor.capture());
        MovimientoStock mov = movCaptor.getValue();
        assertEquals(TipoMovimientoStock.VENTA, mov.getTipo());
        assertEquals(-3, mov.getCantidadDelta());
        assertEquals(7, mov.getStockResultante());
        assertEquals(200, mov.getPedidoId());
        verify(insumoBaseRepository, times(1)).findByIdForUpdate(80L);
    }

    @Test
    @DisplayName("CA-05 / RN-03: Pedido digital puro pasa a SENADO (bloqueado) con 50% y a PAGADO_DISPONIBLE al acreditar SALDO_RESTANTE")
    void shouldTransitionDigitalOrderFromSenadoToPagadoDisponibleAndUnlockDownload_whenFiftyPercentThenBalancePaid() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Producto pack = crearProducto(30, "Mega Pack Escolar", TipoProducto.DIGITAL_PACK);
        Pedido pedido = crearPedido(201, cliente, EstadoPedidoV3.PENDIENTE_PAGO, new BigDecimal("10000.00"));
        PedidoItem itemDigital = crearItem(pedido, 30, null, 1, new BigDecimal("10000.00"));
        pedido.setItems(List.of(itemDigital));

        MpPagoDetalle pagoSena = new MpPagoDetalle(
                "MP-PAY-1",
                "approved",
                "accredited",
                new BigDecimal("5000.00"),
                "201",
                201,
                TipoPago.SENA_50
        );
        MpPagoDetalle pagoSaldo = new MpPagoDetalle(
                "MP-PAY-2",
                "approved",
                "accredited",
                new BigDecimal("5000.00"),
                "201",
                201,
                TipoPago.SALDO_RESTANTE
        );

        when(pedidoRepository.findByIdForUpdate(201)).thenReturn(Optional.of(pedido));
        when(pagoRepository.existsByMpPaymentId("MP-PAY-1")).thenReturn(false);
        when(pagoRepository.existsByMpPaymentId("MP-PAY-2")).thenReturn(false);
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));

        // ACT
        webhookService.procesarNotificacionPago(pagoSena);

        // ASSERT - tras Seña 50%
        assertEquals(EstadoPedidoV3.SENADO, pedido.getEstadoV3());
        assertEquals(new BigDecimal("5000.00"), pedido.getMontoPagado());
        assertEquals(new BigDecimal("5000.00"), pedido.getSaldoPendiente());
        assertFalse(pedido.isPagado());
        assertFalse(itemDigital.isDescargaHabilitada());

        // ACT - Saldo 50% restante
        webhookService.procesarNotificacionPago(pagoSaldo);

        // ASSERT - tras completar 100%
        assertEquals(EstadoPedidoV3.PAGADO_DISPONIBLE, pedido.getEstadoV3());
        assertEquals(new BigDecimal("10000.00"), pedido.getMontoPagado());
        assertEquals(new BigDecimal("0.00"), pedido.getSaldoPendiente());
        assertTrue(pedido.isPagado());
        assertTrue(itemDigital.isDescargaHabilitada());
        verify(pagoRepository, times(2)).save(any(Pago.class));
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
    }

    @Test
    @DisplayName("CA-05 / RN-03: Pedido digital puro abonado al 100% desbloquea descarga inmediatamente")
    void shouldUnlockDigitalOrderImmediately_whenTotal100Paid() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Producto pack = crearProducto(30, "Pack Sublimación", TipoProducto.DIGITAL_PACK);
        Pedido pedido = crearPedido(202, cliente, EstadoPedidoV3.PENDIENTE_PAGO, new BigDecimal("8500.00"));
        PedidoItem itemDigital = crearItem(pedido, 30, null, 1, new BigDecimal("8500.00"));
        pedido.setItems(List.of(itemDigital));

        MpPagoDetalle pagoTotal = new MpPagoDetalle(
                "MP-PAY-100",
                "approved",
                "accredited",
                new BigDecimal("8500.00"),
                "202",
                202,
                TipoPago.TOTAL_100
        );

        when(pedidoRepository.findByIdForUpdate(202)).thenReturn(Optional.of(pedido));
        when(pagoRepository.existsByMpPaymentId("MP-PAY-100")).thenReturn(false);
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));

        // ACT
        webhookService.procesarNotificacionPago(pagoTotal);

        // ASSERT
        assertEquals(EstadoPedidoV3.PAGADO_DISPONIBLE, pedido.getEstadoV3());
        assertEquals(new BigDecimal("8500.00"), pedido.getMontoPagado());
        assertEquals(new BigDecimal("0.00"), pedido.getSaldoPendiente());
        assertTrue(pedido.isPagado());
        assertTrue(itemDigital.isDescargaHabilitada());
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
    }

    @Test
    @DisplayName("CA-06 / RN-04: Stock insuficiente descuenta InsumoBase a negativo, marca requiereReposicion y guarda MovimientoStock")
    void shouldDeductInsumoBaseToNegativeAndMarkRequiereReposicion_whenPhysicalStockIsInsufficient() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Producto remera = crearProducto(10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Modal Blanca M", 1, 2);
        Pedido pedido = crearPedido(203, cliente, EstadoPedidoV3.PENDIENTE_SENA, new BigDecimal("36000.00"));
        PedidoItem item = crearItem(pedido, 10, 80L, 4, new BigDecimal("9000.00"));
        pedido.setItems(List.of(item));

        MpPagoDetalle pagoDetalle = new MpPagoDetalle(
                "MP-PAY-777",
                "approved",
                "accredited",
                new BigDecimal("18000.00"),
                "203",
                203,
                TipoPago.SENA_50
        );

        when(pedidoRepository.findByIdForUpdate(203)).thenReturn(Optional.of(pedido));
        when(pagoRepository.existsByMpPaymentId("MP-PAY-777")).thenReturn(false);
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));

        // ACT
        webhookService.procesarNotificacionPago(pagoDetalle);

        // ASSERT
        assertEquals(-3, insumo.getStockActual());
        assertTrue(pedido.isRequiereReposicion());
        assertTrue(pedido.isStockDescontado());
        assertEquals(EstadoPedidoV3.CONFIRMADO, pedido.getEstadoV3());

        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(movCaptor.capture());
        MovimientoStock mov = movCaptor.getValue();
        assertEquals(TipoMovimientoStock.VENTA, mov.getTipo());
        assertEquals(-4, mov.getCantidadDelta());
        assertEquals(-3, mov.getStockResultante());
        assertEquals(203, mov.getPedidoId());
    }

    @Test
    @DisplayName("CA-05 / RN-03: Pedido mixto con Seña 50% descuenta stock una vez y desbloquea parte digital al saldar 100%")
    void shouldDeductPhysicalStockOnlyOnceAndUnlockDigitalPartOnSecondPayment_whenMixedOrderUsesSena50ThenSaldo() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Producto remera = crearProducto(10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO);
        Producto pack = crearProducto(30, "Pack Escolar", TipoProducto.DIGITAL_PACK);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Modal Blanca M", 5, 2);

        Pedido pedido = crearPedido(204, cliente, EstadoPedidoV3.PENDIENTE_SENA, new BigDecimal("30000.00"));
        PedidoItem itemFisico = crearItem(pedido, 10, 80L, 2, new BigDecimal("10000.00"));
        PedidoItem itemDigital = crearItem(pedido, 30, null, 1, new BigDecimal("10000.00"));
        pedido.setItems(List.of(itemFisico, itemDigital));

        MpPagoDetalle pagoSena = new MpPagoDetalle(
                "MP-MIX-1",
                "approved",
                "accredited",
                new BigDecimal("15000.00"),
                "204",
                204,
                TipoPago.SENA_50
        );
        MpPagoDetalle pagoSaldo = new MpPagoDetalle(
                "MP-MIX-2",
                "approved",
                "accredited",
                new BigDecimal("15000.00"),
                "204",
                204,
                TipoPago.SALDO_RESTANTE
        );

        when(pedidoRepository.findByIdForUpdate(204)).thenReturn(Optional.of(pedido));
        when(pagoRepository.existsByMpPaymentId("MP-MIX-1")).thenReturn(false);
        when(pagoRepository.existsByMpPaymentId("MP-MIX-2")).thenReturn(false);
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));

        // ACT
        webhookService.procesarNotificacionPago(pagoSena);

        // ASSERT - tras Seña 50%
        assertEquals(EstadoPedidoV3.CONFIRMADO, pedido.getEstadoV3());
        assertEquals(3, insumo.getStockActual());
        assertTrue(pedido.isStockDescontado());
        assertFalse(itemDigital.isDescargaHabilitada());

        // ACT - Saldo 50% restante
        webhookService.procesarNotificacionPago(pagoSaldo);

        // ASSERT - tras saldar 100%
        assertEquals(new BigDecimal("0.00"), pedido.getSaldoPendiente());
        assertEquals(new BigDecimal("30000.00"), pedido.getMontoPagado());
        assertTrue(pedido.isPagado());
        assertTrue(itemDigital.isDescargaHabilitada());
        assertEquals(3, insumo.getStockActual());
        verify(insumoBaseRepository, times(1)).findByIdForUpdate(80L);
        verify(movimientoStockRepository, times(1)).save(any(MovimientoStock.class));
    }

    @ParameterizedTest(name = "CA-04: Pago MP con status={0} es ignorado sin mutar pedidos ni stock")
    @ValueSource(strings = {"pending", "rejected"})
    @DisplayName("CA-04: Ignora notificaciones con estado distinto a approved sin modificar pedidos ni stock")
    void shouldIgnoreNonApprovedPaymentWithoutChangingOrderOrStock_whenMpStatusIsPendingOrRejected(String status) {
        // ARRANGE
        MpPagoDetalle pagoNoAprobado = new MpPagoDetalle(
                "MP-PAY-IGNORED",
                status,
                "pending_waiting_transfer",
                new BigDecimal("15000.00"),
                "200",
                200,
                TipoPago.SENA_50
        );

        // ACT
        webhookService.procesarNotificacionPago(pagoNoAprobado);

        // ASSERT
        verifyNoInteractions(pedidoRepository, pagoRepository, productoRepository, insumoBaseRepository, movimientoStockRepository);
    }

    private Cliente crearCliente(int id) {
        Cliente c = new Cliente();
        c.setId(id);
        c.setNombre("Ana");
        c.setApellido("Pérez");
        c.setEmail("ana@correo.com");
        return c;
    }

    private Producto crearProducto(int id, String nombre, TipoProducto tipo) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setCategoriaComercial(tipo == TipoProducto.DIGITAL_PACK ? CategoriaProducto.DIGITAL : CategoriaProducto.TEXTIL);
        p.setTecnicaDefault(tipo == TipoProducto.DIGITAL_PACK ? TecnicaEstampado.NONE : TecnicaEstampado.SUBLIMACION);
        return p;
    }

    private InsumoBase crearInsumoBase(Long id, String nombre, int stockActual, int stockMinimo) {
        InsumoBase i = new InsumoBase();
        i.setId(id);
        i.setNombre(nombre);
        i.setCategoria(CategoriaInsumo.TEXTIL_SUBLIMACION);
        i.setStockActual(stockActual);
        i.setStockMinimo(stockMinimo);
        i.setCostoUnitario(new BigDecimal("4000.00"));
        i.setActivo(true);
        return i;
    }

    private Pedido crearPedido(int id, Cliente cliente, EstadoPedidoV3 estadoV3, BigDecimal total) {
        Pedido p = new Pedido();
        p.setId(id);
        p.setCodigo("MZ-2026-" + id);
        p.setCliente(cliente);
        p.setCanal(CanalPedido.WEB);
        p.setEstadoV3(estadoV3);
        p.setTotalDecimal(total);
        p.setMontoPagado(new BigDecimal("0.00"));
        p.setSaldoPendiente(total);
        p.setMonto(total.doubleValue());
        p.setSaldoRestante(total.doubleValue());
        p.setPagado(false);
        p.setStockDescontado(false);
        p.setRequiereReposicion(false);
        return p;
    }

    private PedidoItem crearItem(Pedido pedido, int productoId, Long insumoBaseId, int cantidad, BigDecimal precioUnitario) {
        PedidoItem item = new PedidoItem();
        item.setPedido(pedido);
        item.setProductoId(productoId);
        item.setNombreProducto("Item " + productoId);
        item.setInsumoBaseId(insumoBaseId);
        item.setCantidad(cantidad);
        item.setPrecioUnitario(precioUnitario.doubleValue());
        item.setPrecioUnitarioAplicado(precioUnitario);
        item.setSubtotalDecimal(precioUnitario.multiply(BigDecimal.valueOf(cantidad)));
        item.setDescargaHabilitada(false);
        return item;
    }
}
