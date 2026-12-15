package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.AlertasStockResponse;
import com.analista.mzsublimaciones.dto.request.ConsumoInsumoRequest;
import com.analista.mzsublimaciones.dto.request.InsumoBaseRequest;
import com.analista.mzsublimaciones.dto.response.InsumoBaseResponse;
import com.analista.mzsublimaciones.dto.response.InsumoConsumibleDto;
import com.analista.mzsublimaciones.dto.response.MovimientoStockResponse;
import com.analista.mzsublimaciones.dto.request.ReposicionInsumoRequest;
import com.analista.mzsublimaciones.service.InsumoBaseService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/insumos-base")
public class InsumoBaseController {

    private final InsumoBaseService insumoBaseService;

    public InsumoBaseController(InsumoBaseService insumoBaseService) {
        this.insumoBaseService = insumoBaseService;
    }

    @GetMapping
    public List<InsumoBaseResponse> listarTodos() {
        return insumoBaseService.listarTodos();
    }

    @GetMapping("/consumibles")
    public List<InsumoConsumibleDto> listarConsumibles() {
        return insumoBaseService.listarConsumibles();
    }

    @GetMapping("/alertas")
    public AlertasStockResponse obtenerAlertas() {
        return insumoBaseService.obtenerAlertas();
    }

    @GetMapping("/{id}")
    public InsumoBaseResponse obtenerPorId(@PathVariable Long id) {
        return insumoBaseService.obtenerPorId(id);
    }

    @PostMapping
    public InsumoBaseResponse crear(@RequestBody InsumoBaseRequest request) {
        return insumoBaseService.crear(request);
    }

    @PutMapping("/{id}")
    public InsumoBaseResponse actualizar(@PathVariable Long id, @RequestBody InsumoBaseRequest request) {
        return insumoBaseService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Long id) {
        insumoBaseService.desactivar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reposicion")
    public InsumoBaseResponse registrarReposicion(
            @PathVariable Long id,
            @RequestBody ReposicionInsumoRequest request,
            Authentication authentication
    ) {
        String email = authentication != null ? authentication.getName() : null;
        return insumoBaseService.registrarReposicion(id, request, email);
    }

    @PostMapping("/{id}/consumo")
    public InsumoConsumibleDto registrarConsumo(
            @PathVariable Long id,
            @RequestBody ConsumoInsumoRequest request,
            Authentication authentication
    ) {
        String email = authentication != null ? authentication.getName() : null;
        return insumoBaseService.registrarBajaConsumible(id, request, email);
    }

    @GetMapping("/{id}/movimientos")
    public List<MovimientoStockResponse> listarMovimientos(@PathVariable Long id) {
        return insumoBaseService.listarMovimientos(id);
    }
}
