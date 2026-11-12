package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.PedidoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link PedidoService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01 to CA-04 and Business Rules RN-01 to RN-05 of [PED-02].
 */
class PedidoServiceTest {

    private PedidoRepository pedidoRepository;
    private ProductoRepository productoRepository;
    private PagoRepository pagoRepository;
    private DisenoService disenoService;
    private PedidoService pedidoService;

    @BeforeEach
    void setUp() {
        pedidoRepository = mock(PedidoRepository.class);
        productoRepository = mock(ProductoRepository.class);
        pagoRepository = mock(PagoRepository.class);
        disenoService = mock(DisenoService.class);
        pedidoService = new PedidoService(pedidoRepository, productoRepository, pagoRepository, disenoService);
    }

    @Test
    @DisplayName("CA-01: Confirma pedido pendiente, descuenta stock y fija expiración de diseños a +7 días")
    void shouldConfirmOrderAndDeductStock_whenOrderIsPendingAndStockIsSufficient() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        pedido.getItems().get(0).getDisenos().add(diseno);
        Producto taza = productoConStock(7, 10);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido confirmado = pedidoService.confirmar(42);

        // ASSERT
        assertEquals("produccion", confirmado.getEstado());
        assertEquals(7, taza.getStock());
        assertEquals(confirmado.getFechaInicioProduccion().plusDays(7), diseno.getFechaExpiracion());
        verify(productoRepository).save(taza);
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("RN-03: Rechaza confirmar un pedido que ya se encuentra en producción")
    void shouldRejectConfirmationWithConflict_whenOrderIsAlreadyInProduction() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.confirmar(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Solo se pueden confirmar pedidos pendientes.", ex.getReason());
        verify(productoRepository, never()).save(any(Producto.class));
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("RN-01: Rechaza la confirmación cuando el stock disponible es insuficiente")
    void shouldRejectConfirmationWithConflict_whenStockIsInsufficient() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        Producto taza = productoConStock(7, 2);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.confirmar(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("No hay stock suficiente de Taza. Disponible: 2.", ex.getReason());
        assertEquals(2, taza.getStock());
        assertEquals("pendiente", pedido.getEstado());
        verify(productoRepository, never()).save(any(Producto.class));
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("RN-02: Rechaza la confirmación de pedido web sin pago ni seña verificada")
    void shouldRejectConfirmationWithConflict_whenWebOrderHasNoVerifiedPayment() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setFormaEntrega("envio");
        pedido.setMonto(15000.0);
        pedido.setSaldoRestante(15000.0);
        pedido.setPagado(false);
        pedido.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.confirmar(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("No se puede confirmar el pedido web sin un pago o seña verificado.", ex.getReason());
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("CA-01/RN-02: Permite confirmar pedido web que cuenta con seña del 50% aprobada")
    void shouldConfirmWebOrderAndDeductStock_whenDepositIsVerified() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setFormaEntrega("retiro");
        pedido.setMonto(15000.0);
        pedido.setSaldoRestante(7500.0);
        pedido.setPagado(false);
        pedido.setEstadoFinanciero(Pedido.FINANCIERO_SENIADO);

        Producto taza = productoConStock(7, 10);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido confirmado = pedidoService.confirmar(42);

        // ASSERT
        assertEquals("produccion", confirmado.getEstado());
        assertEquals(7, taza.getStock());
        verify(productoRepository).save(taza);
    }

    @Test
    @DisplayName("CA-03: Cancela pedido en producción y repone el stock previamente descontado")
    void shouldCancelOrderAndRestoreStock_whenOrderIsInProduction() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        Producto taza = productoConStock(7, 7);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido cancelado = pedidoService.cancelar(42);

        // ASSERT
        assertEquals("cancelado", cancelado.getEstado());
        assertEquals(10, taza.getStock());
        verify(productoRepository).save(taza);
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("RN-03: Rechaza cancelar un pedido que ya se encuentra cancelado")
    void shouldRejectCancellationWithConflict_whenOrderIsAlreadyCancelled() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("cancelado");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.cancelar(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Solo se pueden cancelar pedidos pendientes o en producción.", ex.getReason());
        verify(productoRepository, never()).save(any(Producto.class));
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @ParameterizedTest(name = "CA-03: Cancela pedido en estado {0} eliminando diseños sin modificar stock")
    @ValueSource(strings = {"pendiente", "pendiente_pago"})
    @DisplayName("CA-03: Cancela pedido en pendiente o pendiente_pago eliminando diseños sin tocar stock")
    void shouldCancelOrderAndDeleteDesignsWithoutTouchingStock_whenOrderIsPendingOrPendingPayment(
            String initialStatus
    ) {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado(initialStatus);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido cancelado = pedidoService.cancelar(42);

        // ASSERT
        assertEquals("cancelado", cancelado.getEstado());
        verify(disenoService).eliminarDisenosDelPedido(42);
        verify(productoRepository, never()).findByIdForUpdate(7);
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("CA-02: Avanza pedido de producción a terminado")
    void shouldTransitionToFinished_whenOrderIsInProduction() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido terminado = pedidoService.marcarTerminado(42);

        // ASSERT
        assertEquals("terminado", terminado.getEstado());
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("CA-02: Avanza pedido de terminado a entregado")
    void shouldTransitionToDelivered_whenOrderIsFinished() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("terminado");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido entregado = pedidoService.marcarEntregado(42);

        // ASSERT
        assertEquals("entregado", entregado.getEstado());
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("RN-03: Rechaza marcar terminado cuando el pedido no está en producción")
    void shouldRejectMarkFinishedWithConflict_whenOrderIsNotInProduction() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.marcarTerminado(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Solo se pueden terminar pedidos en producción.", ex.getReason());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("RN-03: Rechaza marcar entregado cuando el pedido no está terminado")
    void shouldRejectMarkDeliveredWithConflict_whenOrderIsNotFinished() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.marcarEntregado(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Solo se pueden entregar pedidos terminados.", ex.getReason());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @ParameterizedTest(name = "RN-05: Bloquea eliminación cuando estado es {0}")
    @ValueSource(strings = {"produccion", "terminado", "entregado"})
    @DisplayName("RN-05: Impide eliminar un pedido que ya descontó stock")
    void shouldRejectDeletionWithConflict_whenOrderAlreadyDeductedStock(String activeStatus) {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado(activeStatus);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.eliminar(42));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals(
                "No se puede eliminar un pedido que ya descontó stock. Cancelalo antes si todavía está en producción.",
                ex.getReason()
        );
        verify(pedidoRepository, never()).delete(any(Pedido.class));
    }

    @Test
    @DisplayName("RN-04: Impide modificar importes o datos comerciales cuando el pedido está en producción")
    void shouldRejectCommercialChangesWithConflict_whenOrderIsInProduction() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        pedido.setMonto(1000);

        Pedido datos = new Pedido();
        datos.setMonto(2000);
        datos.setCantidad(pedido.getCantidad());
        datos.setDetalle(pedido.getDetalle());

        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pedidoService.actualizarDatos(42, datos, null, null));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals(
                "No se pueden modificar productos, cantidades ni importes después de confirmar el pedido.",
                ex.getReason()
        );
        assertEquals(1000, pedido.getMonto());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("CA-04: Confirma pago de Mercado Pago en pendiente_pago, registra Pago y descuenta stock")
    void shouldConfirmMercadoPagoOrderAndDeductStock_whenPaymentIsValid() {
        // ARRANGE
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("pendiente_pago");
        pedido.setFormaEntrega("retiro");
        pedido.setMercadoPagoOrderId("order-mp-42");
        pedido.setMonto(15000.0);

        Producto taza = productoConStock(7, 10);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Pedido confirmado = pedidoService.confirmarPagoMercadoPago(
                42,
                "order-mp-42",
                BigDecimal.valueOf(15000.0)
        );

        // ASSERT
        assertEquals("produccion", confirmado.getEstado());
        assertTrue(confirmado.isPagado());
        assertEquals(0.0, confirmado.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_PAGADO, confirmado.getEstadoFinanciero());
        assertEquals(7, taza.getStock());
        verify(productoRepository).save(taza);
        verify(pagoRepository).save(any(Pago.class));
    }

    private Pedido pedidoPendiente() {
        Pedido pedido = new Pedido();
        pedido.setId(42);
        pedido.setEstado("pendiente");
        pedido.setItems(List.of(item(7, 3)));
        return pedido;
    }

    private PedidoItem item(int productoId, int cantidad) {
        PedidoItem item = new PedidoItem();
        item.setProductoId(productoId);
        item.setCantidad(cantidad);
        return item;
    }

    private Producto productoConStock(int id, int stock) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre("Taza");
        producto.setStock(stock);
        return producto;
    }
}
