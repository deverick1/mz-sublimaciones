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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PagoControllerTest {

    private PagoService pagoService;
    private PagoController controller;

    @BeforeEach
    void setUp() {
        pagoService = mock(PagoService.class);
        controller = new PagoController(pagoService);
    }

    @Test
    @DisplayName("Listar pagos delega en PagoService")
    void listarPagosDelegaEnService() {
        Pago pago = new Pago();
        pago.setId(1);
        when(pagoService.listarPagos()).thenReturn(List.of(pago));

        List<Pago> resultado = controller.listarPagos();

        assertEquals(1, resultado.size());
        assertEquals(1, resultado.get(0).getId());
        verify(pagoService).listarPagos();
    }

    @Test
    @DisplayName("Obtener pago por ID delega en PagoService")
    void obtenerPagoPorIdDelegaEnService() {
        Pago pago = new Pago();
        pago.setId(42);
        when(pagoService.obtenerPago(42)).thenReturn(Optional.of(pago));

        Optional<Pago> resultado = controller.obtenerPago(42);

        assertTrue(resultado.isPresent());
        assertEquals(42, resultado.get().getId());
        verify(pagoService).obtenerPago(42);
    }

    @Test
    @DisplayName("Listar pagos por pedido delega en PagoService")
    void listarPagosPorPedidoDelegaEnService() {
        Pago pago = new Pago();
        pago.setId(10);
        when(pagoService.listarPagosPorPedido(101)).thenReturn(List.of(pago));

        List<Pago> resultado = controller.listarPagosPorPedido(101);

        assertEquals(1, resultado.size());
        assertEquals(10, resultado.get(0).getId());
        verify(pagoService).listarPagosPorPedido(101);
    }

    @Test
    @DisplayName("Guardar pago delega en PagoService")
    void guardarPagoDelegaEnService() {
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.0);
        request.setMetodo("Efectivo");

        Pago creado = new Pago();
        creado.setId(1);
        creado.setMonto(5000.0);
        creado.setMetodo("Efectivo");

        when(pagoService.registrarPago(request)).thenReturn(creado);

        Pago resultado = controller.guardarPago(request);

        assertNotNull(resultado);
        assertEquals(1, resultado.getId());
        verify(pagoService).registrarPago(request);
    }

    @Test
    @DisplayName("Eliminar pago delega en PagoService")
    void eliminarPagoDelegaEnService() {
        String resultado = controller.eliminarPago(5);

        assertEquals("Pago eliminado correctamente", resultado);
        verify(pagoService).eliminarPago(5);
    }

    @Test
    @DisplayName("Vaciar pagos delega en PagoService")
    void vaciarPagosDelegaEnService() {
        String resultado = controller.vaciarPagos();

        assertEquals("Todos los pagos fueron eliminados", resultado);
        verify(pagoService).vaciarPagos();
    }

    @Test
    @DisplayName("Manejador de ResponseStatusException devuelve JSON estructurado con clave error")
    void manejarErrorDePagoDevuelveJsonEstructurado() {
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.BAD_REQUEST, "El pedido asociado es obligatorio");

        ResponseEntity<Map<String, String>> response = controller.manejarErrorDePago(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("El pedido asociado es obligatorio", response.getBody().get("error"));
    }
}
