
package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.CheckoutPagoResponse;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.Service.CheckoutService;
import com.analista.mzsublimaciones.Service.MercadoPagoService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/publico/pedidos")
public class PublicCheckoutController {

    private final CheckoutService checkoutService;
    private final MercadoPagoService mercadoPagoService;

    public PublicCheckoutController(
            CheckoutService checkoutService,
            MercadoPagoService mercadoPagoService
    ) {
        this.checkoutService = checkoutService;
        this.mercadoPagoService = mercadoPagoService;
    }

    @PostMapping
    public ResponseEntity<CheckoutPagoResponse> crearPedido(
            @RequestBody CheckoutPedidoRequest request
    ) {
        CheckoutPedidoResponse pedido =
                checkoutService.registrarPedido(request);

       MercadoPagoService.OrdenCreada orden =
        mercadoPagoService.crearOrder(
                pedido.pedidoId(),
                pedido.total(),
                request.email()
        );

String initPoint = orden.checkoutUrl();
        CheckoutPagoResponse respuesta = new CheckoutPagoResponse(
                pedido.pedidoId(),
                pedido.estado(),
                pedido.cantidadItems(),
                pedido.total(),
                initPoint
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarErrorDeSolicitud(
            ResponseStatusException exception
    ) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of(
                        "error",
                        exception.getReason() == null
                                ? "No se pudo registrar el pedido."
                                : exception.getReason()
                ));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> manejarArchivoDemasiadoGrande() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of(
                        "error",
                        "Los diseños adjuntos superan el tamaño máximo permitido."
                ));
    }
}
