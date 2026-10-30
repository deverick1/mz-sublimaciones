
package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Service.MercadoPagoService;
import com.analista.mzsublimaciones.Service.PedidoService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@RestController
@RequestMapping("/api/publico/mercadopago")
public class MercadoPagoWebhookController {

    private final MercadoPagoService mercadoPagoService;
    private final PedidoService pedidoService;
    private final String webhookSecret;

    public MercadoPagoWebhookController(
            MercadoPagoService mercadoPagoService,
            PedidoService pedidoService,
            @Value("${MERCADOPAGO_WEBHOOK_SECRET:}") String webhookSecret
    ) {
        this.mercadoPagoService = mercadoPagoService;
        this.pedidoService = pedidoService;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> recibirNotificacion(
            @RequestParam(name = "data.id", required = false) String dataId,
            @RequestHeader(name = "x-signature", required = false) String firma,
            @RequestHeader(name = "x-request-id", required = false) String requestId
    ) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "El webhook todavía no está configurado."
            );
        }

        if (dataId == null || dataId.isBlank()
                || !validarFirma(dataId, firma, requestId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Firma de notificación inválida."
            );
        }

        // Consultar la orden real: no confiar únicamente en la notificación.
        Map<?, ?> orden = mercadoPagoService.consultarOrden(dataId);

        String orderId = texto(orden.get("id"));
        String estado = texto(orden.get("status"));
        String detalleEstado = texto(orden.get("status_detail"));
        String referencia = texto(orden.get("external_reference"));
        String importePagado = texto(orden.get("total_paid_amount"));

        // Solo confirmar órdenes acreditadas.
        if (!"processed".equalsIgnoreCase(estado)
                || !"accredited".equalsIgnoreCase(detalleEstado)) {
            return ResponseEntity.ok().build();
        }

        if (!dataId.equals(orderId)
                || referencia == null
                || importePagado == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La respuesta de Mercado Pago no contiene los datos esperados."
            );
        }

        try {
            int pedidoId = Integer.parseInt(referencia);
            BigDecimal importe = new BigDecimal(importePagado);

            pedidoService.confirmarPagoMercadoPago(
                    pedidoId,
                    orderId,
                    importe
            );

        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La referencia o el importe de la orden no son válidos."
            );
        }

        return ResponseEntity.ok().build();
    }

    private boolean validarFirma(
            String dataId,
            String firma,
            String requestId
    ) {
        if (firma == null || firma.isBlank()
                || requestId == null || requestId.isBlank()) {
            return false;
        }

        Map<String, String> campos = new TreeMap<>();

        Arrays.stream(firma.split(","))
                .map(String::trim)
                .forEach(par -> {
                    int separador = par.indexOf('=');
                    if (separador > 0) {
                        campos.put(
                                par.substring(0, separador).trim(),
                                par.substring(separador + 1).trim()
                        );
                    }
                });

        String timestamp = campos.get("ts");
        String firmaRecibida = campos.get("v1");

        if (timestamp == null || firmaRecibida == null) {
            return false;
        }

        try {
            // El timestamp de x-signature se expresa en segundos Unix.
            long instante = Long.parseLong(timestamp);
            long ahora = System.currentTimeMillis() / 1000L;
            long diferencia = Math.abs(ahora - instante);

            // Tolerancia máxima de cinco minutos.
            if (diferencia > 5 * 60L) {
                return false;
            }

            String manifiesto = "id:" + dataId
                    + ";request-id:" + requestId
                    + ";ts:" + timestamp + ";";

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec clave = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(clave);

            byte[] firmaCalculada = mac.doFinal(
                    manifiesto.getBytes(StandardCharsets.UTF_8)
            );

            byte[] firmaEsperada =
                    HexFormat.of().parseHex(firmaRecibida);

            return MessageDigest.isEqual(
                    firmaCalculada,
                    firmaEsperada
            );

        } catch (Exception exception) {
            return false;
        }
    }

    private String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }
}