package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Service.BlanqueoClaveService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/clientes")
public class AdminClienteClaveController {

    private final BlanqueoClaveService blanqueoClaveService;

    public AdminClienteClaveController(BlanqueoClaveService blanqueoClaveService) {
        this.blanqueoClaveService = blanqueoClaveService;
    }

    @PostMapping("/{clienteId}/blanquear-clave")
    public ResponseEntity<Map<String, String>> blanquearClave(
            @PathVariable Integer clienteId,
            Authentication authentication
    ) {
        blanqueoClaveService.blanquearClave(clienteId, authentication == null ? null : authentication.getName());
        return ResponseEntity.ok(Map.of(
                "mensaje",
                "La clave temporal es el correo del cliente y vence en 24 horas. Avisale que debe entrar y cambiarla."
        ));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo blanquear la clave del cliente"));
    }
}
