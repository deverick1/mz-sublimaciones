package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.ReporteFinancieroDto;
import com.analista.mzsublimaciones.Service.ReporteService;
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
