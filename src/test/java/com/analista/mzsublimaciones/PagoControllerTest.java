package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PagoController;
import com.analista.mzsublimaciones.Dto.RegistrarPagoRequest;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Service.PagoService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Suite de pruebas unitarias para {@link PagoController} bajo metodología ATDD y patrón AAA.
 */
class PagoControllerTest {

    private PagoService pagoService;
    private PagoController controller;

    @BeforeEach
    void setUp() {
        pagoService = mock(PagoService.class);
        controller = new PagoController(pagoService);
    }

    @Test
    @DisplayName("shouldDelegateToListAllPayments_whenListarPagosCalled")
    void shouldDelegateToListAllPayments_whenListarPagosCalled() {
        // ARRANGE
        Pago pago = new Pago();
        pago.setId(1);
        when(pagoService.listarPagos()).thenReturn(List.of(pago));

        // ACT
        List<Pago> resultado = controller.listarPagos();

        // ASSERT
        assertEquals(1, resultado.size());
        assertEquals(1, resultado.get(0).getId());
        verify(pagoService).listarPagos();
    }

    @Test
    @DisplayName("shouldDelegateToFindPaymentById_whenObtenerPagoCalled")
    void shouldDelegateToFindPaymentById_whenObtenerPagoCalled() {
        // ARRANGE
        Pago pago = new Pago();
        pago.setId(42);
        when(pagoService.obtenerPago(42)).thenReturn(Optional.of(pago));

        // ACT
        Optional<Pago> resultado = controller.obtenerPago(42);

        // ASSERT
        assertTrue(resultado.isPresent());
        assertEquals(42, resultado.get().getId());
        verify(pagoService).obtenerPago(42);
    }

    @Test
    @DisplayName("shouldDelegateToFindPaymentsByOrderId_whenListarPagosPorPedidoCalled")
    void shouldDelegateToFindPaymentsByOrderId_whenListarPagosPorPedidoCalled() {
        // ARRANGE
        Pago pago = new Pago();
        pago.setId(10);
        when(pagoService.listarPagosPorPedido(101)).thenReturn(List.of(pago));

        // ACT
        List<Pago> resultado = controller.listarPagosPorPedido(101);

        // ASSERT
        assertEquals(1, resultado.size());
        assertEquals(10, resultado.get(0).getId());
        verify(pagoService).listarPagosPorPedido(101);
    }

    @Test
    @DisplayName("CA-02: shouldDelegateToSavePayment_whenGuardarPagoCalled")
    void shouldDelegateToSavePayment_whenGuardarPagoCalled() {
        // ARRANGE
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.0);
        request.setMetodo("Efectivo");

        Pago creado = new Pago();
        creado.setId(1);
        creado.setMonto(5000.0);
        creado.setMetodo("Efectivo");

        when(pagoService.registrarPago(request)).thenReturn(creado);

        // ACT
        Pago resultado = controller.guardarPago(request);

        // ASSERT
        assertNotNull(resultado);
        assertEquals(1, resultado.getId());
        verify(pagoService).registrarPago(request);
    }

    @Test
    @DisplayName("shouldDelegateToDeletePayment_whenEliminarPagoCalled")
    void shouldDelegateToDeletePayment_whenEliminarPagoCalled() {
        // ARRANGE
        int pagoId = 5;

        // ACT
        String resultado = controller.eliminarPago(pagoId);

        // ASSERT
        assertEquals("Pago eliminado correctamente", resultado);
        verify(pagoService).eliminarPago(pagoId);
    }

    @Test
    @DisplayName("shouldDelegateToClearAllPayments_whenVaciarPagosCalled")
    void shouldDelegateToClearAllPayments_whenVaciarPagosCalled() {
        // ARRANGE (No input needed)

        // ACT
        String resultado = controller.vaciarPagos();

        // ASSERT
        assertEquals("Todos los pagos fueron eliminados", resultado);
        verify(pagoService).vaciarPagos();
    }

    @Test
    @DisplayName("shouldReturnStructuredErrorJson_whenResponseStatusExceptionThrown")
    void shouldReturnStructuredErrorJson_whenResponseStatusExceptionThrown() {
        // ARRANGE
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.BAD_REQUEST, "El pedido asociado es obligatorio");

        // ACT
        ResponseEntity<Map<String, String>> response = controller.manejarErrorDePago(ex);

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("El pedido asociado es obligatorio", response.getBody().get("error"));
    }
}
