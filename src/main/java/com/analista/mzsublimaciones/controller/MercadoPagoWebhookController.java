package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.MpPagoDetalle;
import com.analista.mzsublimaciones.service.MercadoPagoCheckoutProClient;
import com.analista.mzsublimaciones.service.MercadoPagoWebhookService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

@RestController
@RequestMapping("/api/publico/mercadopago")
public class MercadoPagoWebhookController {

    private static final long MAX_TOLERANCE_SECONDS = 5 * 60L;

    private final MercadoPagoCheckoutProClient mpClient;
    private final MercadoPagoWebhookService webhookService;
    private final String webhookSecret;

    public MercadoPagoWebhookController(
            MercadoPagoCheckoutProClient mpClient,
            MercadoPagoWebhookService webhookService,
            @Value("${MERCADOPAGO_WEBHOOK_SECRET:}") String webhookSecret
    ) {
        this.mpClient = mpClient;
        this.webhookService = webhookService;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> recibirNotificacion(
            @RequestParam(name = "type", required = false) String typeParam,
            @RequestParam(name = "topic", required = false) String topicParam,
            @RequestParam(name = "data.id", required = false) String dataIdParam,
            @RequestParam(name = "id", required = false) String legacyIdParam,
            @RequestHeader(name = "x-signature", required = false) String firma,
            @RequestHeader(name = "x-request-id", required = false) String requestId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "El webhook todavía no está configurado."
            );
        }

        String dataId = firstNonBlank(dataIdParam, extraerDataIdDeBody(body), legacyIdParam);
        if (dataId == null || dataId.isBlank() || !validarFirma(dataId, firma, requestId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Firma de notificación inválida."
            );
        }

        String topic = firstNonBlank(
                typeParam,
                topicParam,
                body != null ? texto(body.get("type")) : null,
                body != null ? texto(body.get("topic")) : null,
                body != null ? texto(body.get("action")) : null
        );
        if (topic != null && !esTopicoPago(topic)) {
            return ResponseEntity.ok().build();
        }

        MpPagoDetalle pagoDetalle = mpClient.consultarPago(dataId);
        if (pagoDetalle == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La respuesta de Mercado Pago no contiene los datos esperados."
            );
        }

        webhookService.procesarNotificacionPago(pagoDetalle);
        return ResponseEntity.ok().build();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "Error al procesar webhook de Mercado Pago"));
    }

    private boolean esTopicoPago(String topic) {
        String norm = topic.trim().toLowerCase(Locale.ROOT);
        return "payment".equals(norm) || norm.startsWith("payment.");
    }

    private String extraerDataIdDeBody(Map<String, Object> body) {
        if (body == null) {
            return null;
        }
        Object dataObj = body.get("data");
        if (dataObj instanceof Map<?, ?> dataMap) {
            String nestedId = texto(dataMap.get("id"));
            if (nestedId != null && !nestedId.isBlank()) {
                return nestedId;
            }
        }
        return texto(body.get("id"));
    }

    private boolean validarFirma(String dataId, String firma, String requestId) {
        if (firma == null || firma.isBlank() || requestId == null || requestId.isBlank()) {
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
            long instante = Long.parseLong(timestamp);
            long ahora = System.currentTimeMillis() / 1000L;
            if (Math.abs(ahora - instante) > MAX_TOLERANCE_SECONDS) {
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

            byte[] firmaCalculada = mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8));
            byte[] firmaEsperada = HexFormat.of().parseHex(firmaRecibida);
            return MessageDigest.isEqual(firmaCalculada, firmaEsperada);
        } catch (Exception exception) {
            return false;
        }
    }

    private String firstNonBlank(String... candidates) {
        for (String c : candidates) {
            if (c != null && !c.isBlank()) {
                return c.trim();
            }
        }
        return null;
    }

    private String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }
}
