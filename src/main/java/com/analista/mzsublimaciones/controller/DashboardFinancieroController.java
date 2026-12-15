package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.CentroAlertasStockDto;
import com.analista.mzsublimaciones.dto.response.DashboardAdminResponse;
import com.analista.mzsublimaciones.dto.response.ReporteGananciasResponse;
import com.analista.mzsublimaciones.service.DashboardFinancieroService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Map;

/**
 * Controlador REST exclusivo {@code ADMIN} ({@code /api/reportes/**}) para dashboard
 * ejecutivo, ganancias netas reales en {@code BigDecimal} y centro unificado de alertas.
 */
@RestController
@RequestMapping("/api/reportes")
public class DashboardFinancieroController {

    private final DashboardFinancieroService dashboardFinancieroService;

    public DashboardFinancieroController(DashboardFinancieroService dashboardFinancieroService) {
        this.dashboardFinancieroService = dashboardFinancieroService;
    }

    @GetMapping("/dashboard")
    public DashboardAdminResponse obtenerDashboard(
            @RequestParam(name = "desde", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(name = "hasta", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta
    ) {
        return dashboardFinancieroService.obtenerDashboard(desde, hasta);
    }

    @GetMapping("/ganancias")
    public ReporteGananciasResponse obtenerGanancias(
            @RequestParam(name = "desde", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(name = "hasta", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta
    ) {
        return dashboardFinancieroService.obtenerReporteGanancias(desde, hasta);
    }

    @GetMapping("/alertas")
    public CentroAlertasStockDto obtenerAlertas() {
        return dashboardFinancieroService.obtenerCentroAlertas();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo generar el reporte solicitado"));
    }
}
