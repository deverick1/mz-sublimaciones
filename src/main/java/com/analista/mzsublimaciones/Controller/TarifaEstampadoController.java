package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.TarifaEstampadoAdminDto;
import com.analista.mzsublimaciones.Dto.TarifaEstampadoRequest;
import com.analista.mzsublimaciones.Dto.TarifaPublicaDto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Service.TarifaEstampadoService;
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
            @RequestParam(name = "tecnica", required = false) TecnicaEstampado tecnica
    ) {
        return tarifaService.listarPublicas(tecnica);
    }

    @GetMapping("/admin/tarifas")
    public List<TarifaEstampadoAdminDto> listarAdmin() {
        return tarifaService.listarTodasAdmin();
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
