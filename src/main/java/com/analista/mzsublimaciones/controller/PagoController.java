package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.RegistrarPagoRequest;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.service.PagoService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/pagos")
@CrossOrigin(origins = "*")
public class PagoController {

    private final PagoService pagoService;

    public PagoController(PagoService pagoService) {
        this.pagoService = pagoService;
    }

    // Listar todos los pagos
    @GetMapping
    public List<Pago> listarPagos() {
        return pagoService.listarPagos();
    }

    // Obtener un pago por ID
    @GetMapping("/{id}")
    public Optional<Pago> obtenerPago(@PathVariable Integer id) {
        return pagoService.obtenerPago(id);
    }

    // Listar pagos por pedido
    @GetMapping("/pedido/{pedidoId}")
    public List<Pago> listarPagosPorPedido(@PathVariable Integer pedidoId) {
        return pagoService.listarPagosPorPedido(pedidoId);
    }

    // Crear / registrar un pago
    @PostMapping
    public Pago guardarPago(@RequestBody RegistrarPagoRequest request) {
        return pagoService.registrarPago(request);
    }

    // Eliminar un pago
    @DeleteMapping("/{id}")
    public String eliminarPago(@PathVariable Integer id) {
        pagoService.eliminarPago(id);
        return "Pago eliminado correctamente";
    }

    // Vaciar pagos
    @DeleteMapping
    public String vaciarPagos() {
        pagoService.vaciarPagos();
        return "Todos los pagos fueron eliminados";
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarErrorDePago(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() == null
                        ? "No se pudo procesar el pago."
                        : exception.getReason()));
    }
}
