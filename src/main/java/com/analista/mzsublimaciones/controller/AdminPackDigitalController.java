package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.PackDigitalAdminRequest;
import com.analista.mzsublimaciones.dto.response.PackDigitalAdminResponse;
import com.analista.mzsublimaciones.service.PackDigitalAdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/packs-digitales")
public class AdminPackDigitalController {

    private final PackDigitalAdminService packDigitalAdminService;

    public AdminPackDigitalController(PackDigitalAdminService packDigitalAdminService) {
        this.packDigitalAdminService = packDigitalAdminService;
    }

    @GetMapping
    public List<PackDigitalAdminResponse> listarAdmin() {
        return packDigitalAdminService.listarAdmin();
    }

    @GetMapping("/{id}")
    public PackDigitalAdminResponse obtenerAdmin(@PathVariable Integer id) {
        return packDigitalAdminService.obtenerAdmin(id);
    }

    @PostMapping
    public PackDigitalAdminResponse crear(@RequestBody PackDigitalAdminRequest request) {
        return packDigitalAdminService.crear(request);
    }

    @PutMapping("/{id}")
    public PackDigitalAdminResponse actualizar(
            @PathVariable Integer id,
            @RequestBody PackDigitalAdminRequest request
    ) {
        return packDigitalAdminService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) {
        packDigitalAdminService.desactivar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/archivo")
    public PackDigitalAdminResponse subirArchivo(
            @PathVariable Integer id,
            @RequestParam("file") MultipartFile file
    ) {
        return packDigitalAdminService.subirArchivo(id, file);
    }

    @PostMapping("/{id}/portada")
    public PackDigitalAdminResponse subirPortada(
            @PathVariable Integer id,
            @RequestParam("file") MultipartFile file
    ) {
        return packDigitalAdminService.subirPortada(id, file);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "Operación inválida sobre pack digital"));
    }
}
