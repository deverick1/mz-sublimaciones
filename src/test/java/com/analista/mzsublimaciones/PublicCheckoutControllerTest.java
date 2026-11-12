package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PublicCheckoutController;
import com.analista.mzsublimaciones.Dto.CheckoutPagoResponse;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.Service.CheckoutService;
import com.analista.mzsublimaciones.Service.MercadoPagoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link PublicCheckoutController} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-02, CA-03 and Business Rule RN-05 of [WEB-04].
 */
class PublicCheckoutControllerTest {

    private CheckoutService checkoutService;
    private MercadoPagoService mercadoPagoService;
    private PublicCheckoutController controller;

    @BeforeEach
    void setUp() {
        checkoutService = mock(CheckoutService.class);
        mercadoPagoService = mock(MercadoPagoService.class);
        controller = new PublicCheckoutController(checkoutService, mercadoPagoService);
    }

    @Test
    @DisplayName("[WEB-04] CA-02: Registra el pedido con variantes y genera la orden de pago en Mercado Pago")
    void shouldCreateOrderAndGenerateMercadoPagoLink_whenTotalMercadoPagoCheckoutRequested() {
        // ARRANGE
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Lucía Fernández",
                "3624998877",
                "lucia@example.com",
                "envio",
                "Av. Castelli 1234",
                "Tocar timbre",
                List.of(new CheckoutPedidoRequest.Item(
                        3,
                        1,
                        "L",
                        "Blanco",
                        "Estampa frente",
                        List.of()
                ))
        );
        CheckoutPedidoResponse pedidoResponse = new CheckoutPedidoResponse(101, "pendiente_pago", 1, 8500.0);
        when(checkoutService.registrarPedido(any(CheckoutPedidoRequest.class))).thenReturn(pedidoResponse);
        when(mercadoPagoService.crearOrder(eq(101), eq(8500.0), eq("lucia@example.com")))
                .thenReturn(new MercadoPagoService.OrdenCreada(
                        "mp-order-999",
                        "https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=999"
                ));

        // ACT
        ResponseEntity<CheckoutPagoResponse> responseEntity = controller.crearPedido(request);

        // ASSERT
        assertEquals(HttpStatus.CREATED, responseEntity.getStatusCode());
        CheckoutPagoResponse body = responseEntity.getBody();
        assertNotNull(body);
        assertEquals(101, body.pedidoId());
        assertEquals("pendiente_pago", body.estado());
        assertEquals(8500.0, body.total());
        assertEquals("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=999", body.initPoint());
        verify(checkoutService).registrarPedido(request);
        verify(mercadoPagoService).crearOrder(101, 8500.0, "lucia@example.com");
    }

    @Test
    @DisplayName("[WEB-04] CA-03: Transferencia bancaria no invoca Mercado Pago y retorna instrucciones con CBU y Alias")
    void shouldReturnBankTransferInstructionsWithoutCallingMercadoPago_whenTransferMethodSelected() {
        // ARRANGE
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Carlos Gómez",
                "3624112233",
                "carlos@example.com",
                "retiro",
                "",
                "Pasa por el taller",
                "transferencia",
                "total",
                List.of(new CheckoutPedidoRequest.Item(2, 2, "M", "Negro", "", List.of()))
        );
        CheckoutPedidoResponse pedidoResponse = new CheckoutPedidoResponse(202, "pendiente", 1, 12000.0);
        when(checkoutService.registrarPedido(any(CheckoutPedidoRequest.class))).thenReturn(pedidoResponse);

        // ACT
        ResponseEntity<CheckoutPagoResponse> responseEntity = controller.crearPedido(request);

        // ASSERT
        assertEquals(HttpStatus.CREATED, responseEntity.getStatusCode());
        CheckoutPagoResponse body = responseEntity.getBody();
        assertNotNull(body);
        assertEquals(202, body.pedidoId());
        assertEquals("pendiente", body.estado());
        assertEquals("transferencia", body.metodoPago());
        assertNull(body.initPoint());
        assertNotNull(body.instruccionesTransferencia());
        assertTrue(body.instruccionesTransferencia().contains("CBU"));
        assertTrue(body.instruccionesTransferencia().contains("MZ.SUBLIMACIONES.MP"));
        verify(checkoutService).registrarPedido(request);
        verifyNoInteractions(mercadoPagoService);
    }

    @Test
    @DisplayName("[WEB-04] CA-02/RN-05: Cobro con seña en Mercado Pago calcula y solicita exactamente el 50%")
    void shouldChargeFiftyPercentDepositInMercadoPago_whenDepositOptionSelected() {
        // ARRANGE
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Valeria Ruiz",
                "3624556677",
                "valeria@example.com",
                "retiro",
                "",
                "",
                "mercadopago",
                "senia",
                List.of(new CheckoutPedidoRequest.Item(1, 1, null, null, null, List.of()))
        );
        CheckoutPedidoResponse pedidoResponse = new CheckoutPedidoResponse(303, "pendiente_pago", 1, 10000.0);
        when(checkoutService.registrarPedido(any(CheckoutPedidoRequest.class))).thenReturn(pedidoResponse);
        when(mercadoPagoService.crearOrder(eq(303), eq(5000.0), eq("valeria@example.com")))
                .thenReturn(new MercadoPagoService.OrdenCreada(
                        "mp-order-303",
                        "https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=303"
                ));

        // ACT
        ResponseEntity<CheckoutPagoResponse> responseEntity = controller.crearPedido(request);

        // ASSERT
        assertEquals(HttpStatus.CREATED, responseEntity.getStatusCode());
        CheckoutPagoResponse body = responseEntity.getBody();
        assertNotNull(body);
        assertEquals(5000.0, body.montoACobrar());
        assertEquals(10000.0, body.total());
        assertEquals("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=303", body.initPoint());
        verify(mercadoPagoService).crearOrder(303, 5000.0, "valeria@example.com");
    }
}
