package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.CobrarSaldoCajaRequest;
import com.analista.mzsublimaciones.dto.response.CobroSaldoResponse;
import com.analista.mzsublimaciones.dto.response.ResumenCajaPedidoResponse;
import com.analista.mzsublimaciones.service.CajaSaldoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Controlador REST de Caja de Saldos ({@code /api/pagos/caja/**}) para {@code ADMIN} y {@code EMPLEADO}.
 */
@RestController
@RequestMapping("/api/pagos/caja")
public class CajaSaldoController {

    private final CajaSaldoService cajaSaldoService;

    public CajaSaldoController(CajaSaldoService cajaSaldoService) {
        this.cajaSaldoService = cajaSaldoService;
    }

    @PostMapping("/saldo")
    public CobroSaldoResponse cobrarSaldoEnCaja(
            @RequestBody(required = false) CobrarSaldoCajaRequest request,
            Authentication authentication
    ) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        return cajaSaldoService.registrarCobroSaldo(request, authentication.getName());
    }

    @GetMapping("/pedido/{pedidoId}")
    public ResumenCajaPedidoResponse consultarResumenCajaPedido(@PathVariable Integer pedidoId) {
        return cajaSaldoService.obtenerResumenCajaPedido(pedidoId);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo procesar la operación de caja"));
    }
}
