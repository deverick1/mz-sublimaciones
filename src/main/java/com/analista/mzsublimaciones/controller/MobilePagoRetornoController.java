package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.service.MobileReturnUrlValidator;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Map;

/**
 * Puente seguro HTTP -> Deep Link para retornar a la app móvil (Expo Go / build nativo)
 * tras completar el flujo de Mercado Pago Checkout Pro.
 */
@RestController
public class MobilePagoRetornoController {

    private final MobileReturnUrlValidator returnUrlValidator;

    public MobilePagoRetornoController(MobileReturnUrlValidator returnUrlValidator) {
        this.returnUrlValidator = returnUrlValidator;
    }

    @GetMapping("/app/pago-retorno")
    public ResponseEntity<Void> redirigirAAppMovil(
            @RequestParam(name = "pago") String pago,
            @RequestParam(name = "pedidoId", required = false) Integer pedidoId,
            @RequestParam(name = "redirect") String redirect
    ) {
        String target = returnUrlValidator.construirDestinoApp(redirect, pago, pedidoId);
        return ResponseEntity.status(HttpStatus.FOUND)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.LOCATION, URI.create(target).toString())
                .build();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("error", ex.getReason() != null ? ex.getReason() : "Solicitud de retorno inválida"));
    }
}
