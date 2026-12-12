package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.CheckoutProRequest;
import com.analista.mzsublimaciones.dto.response.CheckoutProResponse;
import com.analista.mzsublimaciones.dto.response.SaldoPreferenciaResponse;
import com.analista.mzsublimaciones.service.CheckoutProService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Controlador REST del Checkout Pro web (Seña 50% / Total 100%) y pago de saldo restante desde /perfil.
 */
@RestController
public class CheckoutWebController {

    private final CheckoutProService checkoutProService;

    public CheckoutWebController(CheckoutProService checkoutProService) {
        this.checkoutProService = checkoutProService;
    }

    @PostMapping("/api/publico/checkout/mercadopago")
    public ResponseEntity<CheckoutProResponse> iniciarCheckoutMercadoPago(
            @RequestBody(required = false) CheckoutProRequest request,
            Authentication authentication
    ) {
        String email = extraerEmailAutenticado(authentication);
        CheckoutProResponse response = checkoutProService.iniciarCheckoutWeb(request, email);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/api/cliente/pedidos/{pedidoId}/saldo-preferencia")
    public SaldoPreferenciaResponse generarPreferenciaSaldo(
            @PathVariable Integer pedidoId,
            @RequestParam(name = "mobileReturnUrl", required = false) String mobileReturnUrl,
            Authentication authentication
    ) {
        String email = extraerEmailAutenticado(authentication);
        return checkoutProService.generarPreferenciaSaldoRestante(pedidoId, email, mobileReturnUrl);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo procesar la solicitud de checkout"));
    }

    private String extraerEmailAutenticado(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        return authentication.getName();
    }
}
