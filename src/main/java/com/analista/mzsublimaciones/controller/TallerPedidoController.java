package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.CambiarEstadoTallerRequest;
import com.analista.mzsublimaciones.dto.request.CancelarPedidoTallerRequest;
import com.analista.mzsublimaciones.dto.response.TallerPedidoDetalleResponse;
import com.analista.mzsublimaciones.dto.response.TallerPedidoResumenDto;
import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.service.TallerPedidoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Controlador REST de Taller ({@code /api/pedidos/taller/**}) para {@code ADMIN} y {@code EMPLEADO}.
 * Expone la cola operativa de producción, detalle de orden con archivos de diseño,
 * transiciones de estado y cancelación con devolución de stock.
 */
@RestController
@RequestMapping("/api/pedidos/taller")
public class TallerPedidoController {

    private final TallerPedidoService tallerPedidoService;

    public TallerPedidoController(TallerPedidoService tallerPedidoService) {
        this.tallerPedidoService = tallerPedidoService;
    }

    @GetMapping
    public List<TallerPedidoResumenDto> listarColaTaller(
            @RequestParam(name = "estado", required = false) EstadoPedidoV3 estado,
            @RequestParam(name = "requiereReposicion", required = false) Boolean requiereReposicion,
            @RequestParam(name = "canal", required = false) CanalPedido canal
    ) {
        return tallerPedidoService.listarColaTaller(estado, requiereReposicion, canal);
    }

    @GetMapping("/{pedidoId}")
    public TallerPedidoDetalleResponse obtenerDetalle(
            @PathVariable Integer pedidoId,
            Authentication authentication
    ) {
        return tallerPedidoService.obtenerDetalleTaller(pedidoId, extraerEmail(authentication));
    }

    @PostMapping("/{pedidoId}/estado")
    public TallerPedidoDetalleResponse avanzarEstado(
            @PathVariable Integer pedidoId,
            @RequestBody(required = false) CambiarEstadoTallerRequest request,
            Authentication authentication
    ) {
        return tallerPedidoService.avanzarEstado(pedidoId, request, extraerEmail(authentication));
    }

    @PostMapping("/{pedidoId}/cancelar")
    public TallerPedidoDetalleResponse cancelarPedido(
            @PathVariable Integer pedidoId,
            @RequestBody(required = false) CancelarPedidoTallerRequest request,
            Authentication authentication
    ) {
        return tallerPedidoService.cancelarPedido(pedidoId, request, extraerEmail(authentication));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo procesar la operación de taller"));
    }

    private String extraerEmail(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        return authentication.getName();
    }
}
