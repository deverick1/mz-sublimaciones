package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.dto.request.InsumoRequest;
import com.analista.mzsublimaciones.service.InsumoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/insumos")
@CrossOrigin(origins = "*")
public class InsumoController {

    private final InsumoService insumoService;

    public InsumoController(InsumoService insumoService) {
        this.insumoService = insumoService;
    }

    @GetMapping
    public List<Producto> listarInsumos() {
        return insumoService.listarInsumos();
    }

    @GetMapping("/{id}")
    public Producto obtenerInsumo(@PathVariable Integer id) {
        return insumoService.obtenerInsumo(id);
    }

    @PostMapping
    public Producto guardarInsumo(@RequestBody InsumoRequest request) {
        return insumoService.guardarInsumo(request);
    }

    @PutMapping("/{id}")
    public Producto actualizarInsumo(@PathVariable Integer id, @RequestBody InsumoRequest request) {
        return insumoService.actualizarInsumo(id, request);
    }

    @DeleteMapping("/{id}")
    public String eliminarInsumo(@PathVariable Integer id) {
        return insumoService.eliminarInsumo(id);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}