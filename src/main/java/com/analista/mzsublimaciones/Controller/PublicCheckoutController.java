package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.Service.CheckoutService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/publico/pedidos")
public class PublicCheckoutController {

    private final CheckoutService checkoutService;

    public PublicCheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<CheckoutPedidoResponse> crearPedido(
            @RequestPart("pedido") CheckoutPedidoRequest request,
            @RequestPart(value = "disenos", required = false) List<MultipartFile> disenos
    ) {
        return ResponseEntity.status(201).body(checkoutService.registrarPedido(request, disenos));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarErrorDeSolicitud(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() == null
                        ? "No se pudo registrar el pedido."
                        : exception.getReason()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> manejarArchivoDemasiadoGrande() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of("error", "Los diseños adjuntos superan el tamaño máximo permitido."));
    }
}
