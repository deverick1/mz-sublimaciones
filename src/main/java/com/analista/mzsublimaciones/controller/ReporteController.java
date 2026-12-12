package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.ReporteFinancieroDto;
import com.analista.mzsublimaciones.service.ReporteService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private final ReporteService reporteService;

    public ReporteController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping("/financiero")
    public ResponseEntity<ReporteFinancieroDto> obtenerReporteFinanciero() {
        return ResponseEntity.ok(reporteService.generarReporteFinanciero());
    }
}
