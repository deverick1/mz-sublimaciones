package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.ProductoAdminRequest;
import com.analista.mzsublimaciones.dto.response.ProductoAdminResponse;
import com.analista.mzsublimaciones.service.CatalogoProductoService;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/admin/productos")
public class AdminProductoController {

    private final CatalogoProductoService catalogoProductoService;

    public AdminProductoController(CatalogoProductoService catalogoProductoService) {
        this.catalogoProductoService = catalogoProductoService;
    }

    @GetMapping
    public List<ProductoAdminResponse> listarAdmin() {
        return catalogoProductoService.listarAdmin();
    }

    @GetMapping("/{id}")
    public ProductoAdminResponse obtenerAdmin(@PathVariable Integer id) {
        return catalogoProductoService.obtenerAdmin(id);
    }

    @PostMapping
    public ProductoAdminResponse crearAdmin(@RequestBody ProductoAdminRequest request) {
        return catalogoProductoService.crearAdmin(request);
    }

    @PutMapping("/{id}")
    public ProductoAdminResponse actualizarAdmin(
            @PathVariable Integer id,
            @RequestBody ProductoAdminRequest request
    ) {
        return catalogoProductoService.actualizarAdmin(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivarAdmin(@PathVariable Integer id) {
        catalogoProductoService.desactivarAdmin(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/portada")
    public ProductoAdminResponse subirPortada(
            @PathVariable Integer id,
            @RequestParam("file") MultipartFile file
    ) {
        return catalogoProductoService.actualizarPortada(id, file);
    }
}
