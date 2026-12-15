package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.PedidoOperativoResponse;
import com.analista.mzsublimaciones.dto.request.PedidoPresencialRequest;
import com.analista.mzsublimaciones.service.PedidoPresencialService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Controlador REST de Mostrador Presencial ({@code POST /api/pedidos/presencial})
 * accesible para {@code ADMIN} y {@code EMPLEADO}.
 */
@RestController
@RequestMapping("/api/pedidos")
public class MostradorPedidoController {

    private final PedidoPresencialService pedidoPresencialService;

    public MostradorPedidoController(PedidoPresencialService pedidoPresencialService) {
        this.pedidoPresencialService = pedidoPresencialService;
    }

    @PostMapping("/presencial")
    public ResponseEntity<PedidoOperativoResponse> crearPedidoPresencial(
            @RequestBody(required = false) PedidoPresencialRequest request,
            Authentication authentication
    ) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        PedidoOperativoResponse response = pedidoPresencialService.registrarPedidoPresencial(
                request,
                authentication.getName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo registrar el pedido presencial"));
    }
}
