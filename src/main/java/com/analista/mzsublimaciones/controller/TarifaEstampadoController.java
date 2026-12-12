package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.TarifaBajadaPlanchaDto;
import com.analista.mzsublimaciones.dto.request.TarifaBajadaPlanchaRequest;
import com.analista.mzsublimaciones.dto.response.TarifaEstampadoAdminDto;
import com.analista.mzsublimaciones.dto.request.TarifaEstampadoRequest;
import com.analista.mzsublimaciones.dto.response.TarifaPublicaDto;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.service.TarifaEstampadoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TarifaEstampadoController {

    private final TarifaEstampadoService tarifaService;

    public TarifaEstampadoController(TarifaEstampadoService tarifaService) {
        this.tarifaService = tarifaService;
    }

    @GetMapping("/publico/tarifas")
    public List<TarifaPublicaDto> listarPublicas(
            @RequestParam(name = "tecnica", required = false) TecnicaEstampado tecnica,
            @RequestParam(name = "categoriaProducto", required = false) CategoriaProducto categoriaProducto
    ) {
        return categoriaProducto == null
                ? tarifaService.listarPublicas(tecnica)
                : tarifaService.listarPublicas(tecnica, categoriaProducto);
    }

    public List<TarifaPublicaDto> listarPublicas(TecnicaEstampado tecnica) {
        return tarifaService.listarPublicas(tecnica);
    }

    @GetMapping("/publico/tarifas/bajada-plancha")
    public TarifaBajadaPlanchaDto obtenerBajadaPlanchaPublica() {
        return tarifaService.obtenerPrecioBajadaPlancha();
    }

    @GetMapping("/admin/tarifas")
    public List<TarifaEstampadoAdminDto> listarAdmin() {
        return tarifaService.listarTodasAdmin();
    }

    @GetMapping("/admin/tarifas/bajada-plancha")
    public TarifaBajadaPlanchaDto obtenerBajadaPlanchaAdmin() {
        return tarifaService.obtenerPrecioBajadaPlancha();
    }

    @PutMapping("/admin/tarifas/bajada-plancha")
    public TarifaBajadaPlanchaDto actualizarBajadaPlanchaAdmin(@RequestBody TarifaBajadaPlanchaRequest request) {
        return tarifaService.actualizarPrecioBajadaPlancha(request);
    }

    @PostMapping("/admin/tarifas")
    public TarifaEstampadoAdminDto crear(@RequestBody TarifaEstampadoRequest request) {
        return tarifaService.crear(request);
    }

    @PutMapping("/admin/tarifas/{id}")
    public TarifaEstampadoAdminDto actualizar(
            @PathVariable Long id,
            @RequestBody TarifaEstampadoRequest request
    ) {
        return tarifaService.actualizar(id, request);
    }

    @DeleteMapping("/admin/tarifas/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Long id) {
        tarifaService.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
