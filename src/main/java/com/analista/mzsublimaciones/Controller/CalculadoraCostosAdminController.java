package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.CalculadoraConfigRequest;
import com.analista.mzsublimaciones.Dto.CalculadoraDtfPresupuestoRequest;
import com.analista.mzsublimaciones.Dto.CalculadoraDtfPresupuestoResponse;
import com.analista.mzsublimaciones.Dto.CalculadoraEstadoResponse;
import com.analista.mzsublimaciones.Dto.CalculadoraPresupuestoRequest;
import com.analista.mzsublimaciones.Dto.CalculadoraPresupuestoResponse;
import com.analista.mzsublimaciones.Dto.CalculadoraSimulacionResponse;
import com.analista.mzsublimaciones.Service.CalculadoraCostosAdminService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/calculadora")
public class CalculadoraCostosAdminController {

    private final CalculadoraCostosAdminService calculadoraService;

    public CalculadoraCostosAdminController(CalculadoraCostosAdminService calculadoraService) {
        this.calculadoraService = calculadoraService;
    }

    @GetMapping("/configuracion")
    public CalculadoraEstadoResponse obtenerConfiguracion() {
        return calculadoraService.obtenerEstado();
    }

    @PostMapping("/simular")
    public CalculadoraSimulacionResponse simular(@RequestBody CalculadoraConfigRequest request) {
        return calculadoraService.simular(request);
    }

    @PostMapping("/aplicar")
    public CalculadoraEstadoResponse aplicar(@RequestBody CalculadoraConfigRequest request) {
        return calculadoraService.aplicar(request);
    }

    @PostMapping("/presupuestar")
    public CalculadoraPresupuestoResponse presupuestar(@RequestBody CalculadoraPresupuestoRequest request) {
        return calculadoraService.presupuestar(request);
    }

    @PostMapping("/presupuestar-dtf")
    public CalculadoraDtfPresupuestoResponse presupuestarDtf(@RequestBody CalculadoraDtfPresupuestoRequest request) {
        return calculadoraService.presupuestarDtf(request);
    }
}
