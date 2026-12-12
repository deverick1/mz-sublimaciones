
package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.CheckoutPagoResponse;
import com.analista.mzsublimaciones.dto.request.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.dto.response.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.service.CheckoutService;
import com.analista.mzsublimaciones.service.ConfiguracionPagoService;
import com.analista.mzsublimaciones.service.MercadoPagoService;

import org.springframework.beans.factory.annotation.Autowired;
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
    private final ConfiguracionPagoService configuracionPagoService;

    public PublicCheckoutController(
            CheckoutService checkoutService,
            MercadoPagoService mercadoPagoService
    ) {
        this(checkoutService, mercadoPagoService, null);
    }

    @Autowired
    public PublicCheckoutController(
            CheckoutService checkoutService,
            MercadoPagoService mercadoPagoService,
            ConfiguracionPagoService configuracionPagoService
    ) {
        this.checkoutService = checkoutService;
        this.mercadoPagoService = mercadoPagoService;
        this.configuracionPagoService = configuracionPagoService;
    }

    @PostMapping
    public ResponseEntity<CheckoutPagoResponse> crearPedido(
            @RequestBody CheckoutPedidoRequest request
    ) {
        CheckoutPedidoResponse pedido =
                checkoutService.registrarPedido(request);

        String metodoPago = request.metodoPago() != null ? request.metodoPago().trim().toLowerCase() : "mercadopago";
        String tipoCobro = request.tipoCobro() != null ? request.tipoCobro().trim().toLowerCase() : "total";

        if ("transferencia".equals(metodoPago)) {
            // [WEB-04] CA-1 y CA-3: Transferencia Bancaria
            String instrucciones = configuracionPagoService != null
                    ? configuracionPagoService.construirInstruccionesTransferencia(pedido.pedidoId())
                    : "CBU: 0000003100010002000300 | Alias: MZ.SUBLIMACIONES.MP | Titular: Alexis Marangoni | Banco: Mercado Pago / Chaco. Envianos el comprobante por WhatsApp indicando el pedido #" + pedido.pedidoId();
            CheckoutPagoResponse respuesta = new CheckoutPagoResponse(
                    pedido.pedidoId(),
                    pedido.estado(),
                    pedido.cantidadItems(),
                    pedido.total(),
                    pedido.total(),
                    "transferencia",
                    null,
                    instrucciones
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
        }

        // [WEB-04] CA-2: Mercado Pago (opción 50% de seña o 100% total)
        double montoACobrar = "senia".equals(tipoCobro)
                ? Math.round(pedido.total() * 50.0) / 100.0
                : pedido.total();

        MercadoPagoService.OrdenCreada orden =
                mercadoPagoService.crearOrder(
                        pedido.pedidoId(),
                        montoACobrar,
                        request.email()
                );

        String initPoint = orden.checkoutUrl();
        CheckoutPagoResponse respuesta = new CheckoutPagoResponse(
                pedido.pedidoId(),
                pedido.estado(),
                pedido.cantidadItems(),
                pedido.total(),
                montoACobrar,
                "mercadopago",
                initPoint,
                null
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
