package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.NotificacionEmailDto;
import com.analista.mzsublimaciones.Model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.Service.NotificacionEmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Controlador REST exclusivo {@code ADMIN} ({@code /api/admin/notificaciones-email/**})
 * para auditar y reintentar envíos de correos electrónicos del sistema.
 */
@RestController
@RequestMapping("/api/admin/notificaciones-email")
public class NotificacionAdminController {

    private final NotificacionEmailService notificacionEmailService;

    public NotificacionAdminController(NotificacionEmailService notificacionEmailService) {
        this.notificacionEmailService = notificacionEmailService;
    }

    @GetMapping
    public List<NotificacionEmailDto> listarNotificaciones(
            @RequestParam(name = "estado", required = false) EstadoNotificacionEmail estado,
            @RequestParam(name = "pedidoId", required = false) Integer pedidoId
    ) {
        return notificacionEmailService.listarNotificaciones(estado, pedidoId);
    }

    @PostMapping("/{id}/reintentar")
    public NotificacionEmailDto reintentarNotificacion(@PathVariable Long id) {
        return notificacionEmailService.reintentarNotificacion(id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo procesar la operación de notificación"));
    }
}
