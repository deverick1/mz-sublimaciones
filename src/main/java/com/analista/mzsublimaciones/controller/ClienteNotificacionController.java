package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.NotificacionClienteLecturaMasivaResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResumenResponseDTO;
import com.analista.mzsublimaciones.service.NotificacionClienteService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cliente/notificaciones")
public class ClienteNotificacionController {

    private final NotificacionClienteService notificacionClienteService;

    public ClienteNotificacionController(NotificacionClienteService notificacionClienteService) {
        this.notificacionClienteService = notificacionClienteService;
    }

    @GetMapping
    public ResponseEntity<NotificacionClienteResumenResponseDTO> listarNotificaciones(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        NotificacionClienteResumenResponseDTO resumen =
                notificacionClienteService.obtenerResumenParaCliente(authentication.getName());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(resumen);
    }

    @PatchMapping("/{id}/leer")
    public ResponseEntity<NotificacionClienteResponseDTO> marcarComoLeida(
            @PathVariable Long id,
            Authentication authentication
    ) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        NotificacionClienteResponseDTO actualizada =
                notificacionClienteService.marcarComoLeida(id, authentication.getName());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(actualizada);
    }

    @PatchMapping("/leer-todas")
    public ResponseEntity<NotificacionClienteLecturaMasivaResponseDTO> marcarTodasComoLeidas(
            Authentication authentication
    ) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        NotificacionClienteLecturaMasivaResponseDTO resultado =
                notificacionClienteService.marcarTodasComoLeidas(authentication.getName());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(resultado);
    }
}
