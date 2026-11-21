package com.analista.mzsublimaciones.Controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Endpoint público de verificación de salud operativa ({@code GET /api/publico/health})
 * para balanceadores, reverse proxy y monitoreo en producción.
 */
@RestController
@RequestMapping("/api/publico")
public class PublicHealthController {

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "mz-sublimaciones",
                "version", "3.1",
                "timestamp", Instant.now().toString()
        );
    }
}
