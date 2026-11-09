package com.analista.mzsublimaciones;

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
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    void confirmaPedidoYDescuentaStockUnaSolaVez() {
        Pedido pedido = pedidoPendiente();
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        pedido.getItems().get(0).getDisenos().add(diseno);
        Producto taza = productoConStock(7, 10);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Pedido confirmado = pedidoService.confirmar(42);

        assertEquals("produccion", confirmado.getEstado());
        assertEquals(7, taza.getStock());
        assertEquals(confirmado.getFechaInicioProduccion().plusDays(7), diseno.getFechaExpiracion());
        verify(productoRepository).save(taza);

        assertThrows(ResponseStatusException.class, () -> pedidoService.confirmar(42));
        assertEquals(7, taza.getStock());
        verify(productoRepository).save(taza);
    }

    @Test
    void rechazaConfirmacionSiElStockEsInsuficiente() {
        Pedido pedido = pedidoPendiente();
        Producto taza = productoConStock(7, 2);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));

        assertThrows(ResponseStatusException.class, () -> pedidoService.confirmar(42));

        assertEquals(2, taza.getStock());
        assertEquals("pendiente", pedido.getEstado());
        verify(productoRepository, never()).save(any(Producto.class));
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void rechazaConfirmacionDePedidoWebSinPago() {
        Pedido pedido = pedidoPendiente();
        pedido.setFormaEntrega("envio");
        pedido.setMonto(15000.0);
        pedido.setSaldoRestante(15000.0);
        pedido.setPagado(false);
        pedido.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);

        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        assertThrows(ResponseStatusException.class, () -> pedidoService.confirmar(42));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    void permiteConfirmacionDePedidoWebConSeniaAprobada() {
        Pedido pedido = pedidoPendiente();
        pedido.setFormaEntrega("retiro");
        pedido.setMonto(15000.0);
        pedido.setSaldoRestante(7500.0); // 50% abonado
        pedido.setPagado(false);
        pedido.setEstadoFinanciero(Pedido.FINANCIERO_SENIADO);

        Producto taza = productoConStock(7, 10);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Pedido confirmado = pedidoService.confirmar(42);

        assertEquals("produccion", confirmado.getEstado());
        assertEquals(7, taza.getStock());
        verify(productoRepository).save(taza);
    }

    @Test
    void cancelarPedidoEnProduccionReponeStock() {
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        Producto taza = productoConStock(7, 7);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Pedido cancelado = pedidoService.cancelar(42);

        assertEquals("cancelado", cancelado.getEstado());
        assertEquals(10, taza.getStock());
        verify(productoRepository).save(taza);

        assertThrows(ResponseStatusException.class, () -> pedidoService.cancelar(42));
        assertEquals(10, taza.getStock());
        verify(productoRepository).save(taza);
    }

    @Test
    void cancelarPedidoPendienteNoModificaStock() {
        Pedido pedido = pedidoPendiente();
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Pedido cancelado = pedidoService.cancelar(42);

        assertEquals("cancelado", cancelado.getEstado());
        verify(productoRepository, never()).findByIdForUpdate(7);
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    void avanzaProduccionATerminadoYLuegoAEntregado() {
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("terminado", pedidoService.marcarTerminado(42).getEstado());
        assertEquals("entregado", pedidoService.marcarEntregado(42).getEstado());
    }

    @Test
    void noPermiteSaltarTransicionesDelCiclo() {
        Pedido pedido = pedidoPendiente();
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        assertThrows(ResponseStatusException.class, () -> pedidoService.marcarTerminado(42));
        assertThrows(ResponseStatusException.class, () -> pedidoService.marcarEntregado(42));
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void noPermiteEliminarPedidoQueYaDescontoStock() {
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("terminado");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        assertThrows(ResponseStatusException.class, () -> pedidoService.eliminar(42));

        verify(pedidoRepository, never()).delete(any(Pedido.class));
    }

    @Test
    void noPermiteModificarImporteDePedidoEnProduccion() {
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("produccion");
        pedido.setMonto(1000);
        Pedido datos = new Pedido();
        datos.setMonto(2000);
        datos.setCantidad(pedido.getCantidad());
        datos.setDetalle(pedido.getDetalle());
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        assertThrows(ResponseStatusException.class,
                () -> pedidoService.actualizarDatos(42, datos, null, null));

        assertEquals(1000, pedido.getMonto());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void confirmarPagoMercadoPagoAceptaPendientePagoYDescuentaStock() {
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("pendiente_pago");
        pedido.setFormaEntrega("retiro");
        pedido.setMercadoPagoOrderId("order-mp-42");
        pedido.setMonto(15000.0);

        Producto taza = productoConStock(7, 10);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(productoRepository.findByIdForUpdate(7)).thenReturn(Optional.of(taza));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Pedido confirmado = pedidoService.confirmarPagoMercadoPago(
                42,
                "order-mp-42",
                java.math.BigDecimal.valueOf(15000.0)
        );

        assertEquals("produccion", confirmado.getEstado());
        assertEquals(true, confirmado.isPagado());
        assertEquals(7, taza.getStock());
        verify(productoRepository).save(taza);
    }

    @Test
    void cancelarPedidoEnPendientePagoNoModificaStock() {
        Pedido pedido = pedidoPendiente();
        pedido.setEstado("pendiente_pago");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Pedido cancelado = pedidoService.cancelar(42);

        assertEquals("cancelado", cancelado.getEstado());
        verify(disenoService).eliminarDisenosDelPedido(42);
        verify(productoRepository, never()).findByIdForUpdate(7);
        verify(productoRepository, never()).save(any(Producto.class));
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
