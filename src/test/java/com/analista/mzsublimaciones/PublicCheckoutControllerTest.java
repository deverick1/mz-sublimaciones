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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    @DisplayName("Crear pedido registra el pedido con variantes y genera la orden de pago en Mercado Pago")
    void crearPedidoRegistraPedidoYGeneraOrdenMercadoPago() {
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

        CheckoutPedidoResponse pedidoResponse = new CheckoutPedidoResponse(
                101,
                "pendiente_pago",
                1,
                8500.0
        );

        when(checkoutService.registrarPedido(any(CheckoutPedidoRequest.class)))
                .thenReturn(pedidoResponse);

        when(mercadoPagoService.crearOrder(eq(101), eq(8500.0), eq("lucia@example.com")))
                .thenReturn(new MercadoPagoService.OrdenCreada(
                        "mp-order-999",
                        "https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=999"
                ));

        ResponseEntity<CheckoutPagoResponse> responseEntity = controller.crearPedido(request);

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
}

