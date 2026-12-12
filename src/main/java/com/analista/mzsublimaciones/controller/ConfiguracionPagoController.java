package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.ConfiguracionPagoDto;
import com.analista.mzsublimaciones.dto.request.ConfiguracionPagoRequest;
import com.analista.mzsublimaciones.service.ConfiguracionPagoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ConfiguracionPagoController {

    private final ConfiguracionPagoService configuracionPagoService;

    public ConfiguracionPagoController(ConfiguracionPagoService configuracionPagoService) {
        this.configuracionPagoService = configuracionPagoService;
    }

    @GetMapping("/publico/configuracion-pago")
    public ConfiguracionPagoDto obtenerPublica() {
        return configuracionPagoService.obtenerConfiguracion();
    }

    @GetMapping("/admin/configuracion-pago")
    public ConfiguracionPagoDto obtenerAdmin() {
        return configuracionPagoService.obtenerConfiguracion();
    }

    @PutMapping("/admin/configuracion-pago")
    public ConfiguracionPagoDto actualizarAdmin(@RequestBody ConfiguracionPagoRequest request) {
        return configuracionPagoService.actualizar(request);
    }
}
