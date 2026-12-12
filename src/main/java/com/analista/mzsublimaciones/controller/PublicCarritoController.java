package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.dto.request.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.dto.response.InsumoVariantePublicaDto;
import com.analista.mzsublimaciones.model.CategoriaInsumo;
import com.analista.mzsublimaciones.service.InsumoBaseService;
import com.analista.mzsublimaciones.service.PricingEngineService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/publico")
public class PublicCarritoController {

    private final PricingEngineService pricingEngineService;
    private final InsumoBaseService insumoBaseService;

    public PublicCarritoController(
            PricingEngineService pricingEngineService,
            InsumoBaseService insumoBaseService
    ) {
        this.pricingEngineService = pricingEngineService;
        this.insumoBaseService = insumoBaseService;
    }

    @PostMapping("/carrito/cotizar")
    public CotizacionCarritoPublicaResponse cotizar(@RequestBody(required = false) CotizacionCarritoRequest request) {
        return pricingEngineService.cotizarPublico(request);
    }

    @GetMapping("/insumos-disponibles")
    public List<InsumoVariantePublicaDto> listarInsumosDisponibles(
            @RequestParam(name = "categoria", required = false) CategoriaInsumo categoria
    ) {
        return insumoBaseService.listarVariantesPublicas(categoria);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "Solicitud inválida"));
    }
}
