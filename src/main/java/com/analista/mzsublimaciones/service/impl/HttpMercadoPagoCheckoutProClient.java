package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.service.MercadoPagoCheckoutProClient;
import com.analista.mzsublimaciones.service.MobileReturnUrlValidator;
import com.analista.mzsublimaciones.dto.response.MpPagoDetalle;
import com.analista.mzsublimaciones.dto.response.MpPreferenciaCreada;
import com.analista.mzsublimaciones.dto.request.MpPreferenciaRequest;
import com.analista.mzsublimaciones.model.TipoPago;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Implementación HTTP sobre {@link RestClient} contra la API Checkout Pro de Mercado Pago.
 */
@Service
public class HttpMercadoPagoCheckoutProClient implements MercadoPagoCheckoutProClient {

    private final RestClient restClient;
    private final String accessToken;
    private final String appBaseUrl;
    private final boolean sandbox;
    private final MobileReturnUrlValidator mobileReturnUrlValidator;

    public HttpMercadoPagoCheckoutProClient(
            RestClient.Builder restClientBuilder,
            String accessToken,
            String appBaseUrl,
            boolean sandbox
    ) {
        this(restClientBuilder, accessToken, appBaseUrl, sandbox, new MobileReturnUrlValidator(false));
    }

    @Autowired
    public HttpMercadoPagoCheckoutProClient(
            RestClient.Builder restClientBuilder,
            @Value("${MERCADOPAGO_ACCESS_TOKEN:}") String accessToken,
            @Value("${APP_BASE_URL:https://devon-correlation-spending-she.trycloudflare.com}") String appBaseUrl,
            @Value("${MERCADOPAGO_SANDBOX:false}") boolean sandbox,
            MobileReturnUrlValidator mobileReturnUrlValidator
    ) {
        this.restClient = restClientBuilder
                .baseUrl("https://api.mercadopago.com")
                .build();
        this.accessToken = accessToken;
        this.appBaseUrl = appBaseUrl != null ? appBaseUrl.trim() : "http://localhost:8080";
        this.sandbox = sandbox;
        this.mobileReturnUrlValidator = mobileReturnUrlValidator != null
                ? mobileReturnUrlValidator
                : new MobileReturnUrlValidator(false);
    }

    @Override
    public MpPreferenciaCreada crearPreferencia(MpPreferenciaRequest request) {
        validarCredenciales();

        if (request == null || request.pedidoId() == null || request.monto() == null
                || request.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos inválidos para preferencia de Mercado Pago.");
        }

        BigDecimal importe = request.monto().setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", String.valueOf(request.pedidoId()));
        item.put("title", request.titulo() != null && !request.titulo().isBlank()
                ? request.titulo()
                : "Pedido MZ Sublimaciones #" + request.pedidoId());
        item.put("quantity", 1);
        item.put("currency_id", "ARS");
        item.put("unit_price", importe);

        Map<String, Object> payer = new LinkedHashMap<>();
        if (request.payerNombre() != null && !request.payerNombre().isBlank()) {
            payer.put("name", request.payerNombre().trim());
        }
        if (request.payerEmail() != null && !request.payerEmail().isBlank()) {
            payer.put("email", request.payerEmail().trim());
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("pedido_id", request.pedidoId());
        if (request.codigoPedido() != null) {
            metadata.put("codigo_pedido", request.codigoPedido());
        }
        if (request.tipoPago() != null) {
            metadata.put("tipo_pago", request.tipoPago().name());
        }

        String baseUrl = normalizarBaseUrl(appBaseUrl);
        Map<String, Object> backUrls = construirBackUrls(baseUrl, request.pedidoId(), request.mobileReturnUrl());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", List.of(item));
        if (!payer.isEmpty()) {
            body.put("payer", payer);
        }
        body.put("external_reference", String.valueOf(request.pedidoId()));
        body.put("metadata", metadata);
        body.put("back_urls", backUrls);
        if (baseUrl.startsWith("https://")) {
            body.put("auto_return", "approved");
            body.put("notification_url", baseUrl + "/api/publico/mercadopago/webhook");
        }

        try {
            Map<?, ?> respuesta = restClient.post()
                    .uri("/checkout/preferences")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .header("X-Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (respuesta == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Mercado Pago devolvió una respuesta vacía al crear la preferencia.");
            }

            String preferenceId = texto(respuesta.get("id"));
            String prodInitPoint = texto(respuesta.get("init_point"));
            String sandboxInitPoint = texto(respuesta.get("sandbox_init_point"));
            String selectedInitPoint = sandbox && sandboxInitPoint != null && !sandboxInitPoint.isBlank()
                    ? sandboxInitPoint
                    : prodInitPoint;

            if (preferenceId == null || preferenceId.isBlank()
                    || selectedInitPoint == null || selectedInitPoint.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Mercado Pago no devolvió el ID de preferencia ni la URL de Checkout Pro.");
            }

            return new MpPreferenciaCreada(preferenceId, selectedInitPoint);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo generar la preferencia de pago en Mercado Pago.");
        }
    }

    @Override
    public MpPagoDetalle consultarPago(String mpPaymentId) {
        validarCredenciales();

        if (mpPaymentId == null || mpPaymentId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El ID de pago es obligatorio.");
        }

        try {
            Map<?, ?> respuesta = restClient.get()
                    .uri("/v1/payments/{id}", mpPaymentId.trim())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(Map.class);

            if (respuesta == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Mercado Pago devolvió una respuesta vacía al consultar el pago.");
            }

            String resolvedId = texto(respuesta.get("id"));
            if (resolvedId == null || resolvedId.isBlank()) {
                resolvedId = mpPaymentId.trim();
            }
            String status = texto(respuesta.get("status"));
            String statusDetail = texto(respuesta.get("status_detail"));
            BigDecimal amount = extraerDecimal(respuesta.get("transaction_amount"));
            String externalReference = texto(respuesta.get("external_reference"));

            Integer metadataPedidoId = null;
            TipoPago metadataTipoPago = null;
            Object rawMetadata = respuesta.get("metadata");
            if (rawMetadata instanceof Map<?, ?> metadata) {
                metadataPedidoId = extraerEntero(metadata.get("pedido_id"));
                metadataTipoPago = extraerTipoPago(metadata.get("tipo_pago"));
            }

            return new MpPagoDetalle(
                    resolvedId,
                    status,
                    statusDetail,
                    amount,
                    externalReference,
                    metadataPedidoId,
                    metadataTipoPago
            );
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo consultar el pago en Mercado Pago.");
        }
    }

    private void validarCredenciales() {
        if (accessToken == null || accessToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Falta configurar MERCADOPAGO_ACCESS_TOKEN.");
        }
    }

    private Map<String, Object> construirBackUrls(String baseUrl, Integer pedidoId, String mobileReturnUrl) {
        if (mobileReturnUrl != null && !mobileReturnUrl.isBlank()) {
            return Map.of(
                    "success", mobileReturnUrlValidator.construirUrlPuente(baseUrl, "aprobado", pedidoId, mobileReturnUrl),
                    "pending", mobileReturnUrlValidator.construirUrlPuente(baseUrl, "pendiente", pedidoId, mobileReturnUrl),
                    "failure", mobileReturnUrlValidator.construirUrlPuente(baseUrl, "rechazado", pedidoId, mobileReturnUrl)
            );
        }
        return Map.of(
                "success", baseUrl + "/perfil?pago=aprobado&pedidoId=" + pedidoId,
                "pending", baseUrl + "/perfil?pago=pendiente&pedidoId=" + pedidoId,
                "failure", baseUrl + "/carrito?pago=rechazado&pedidoId=" + pedidoId
        );
    }

    private String normalizarBaseUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return "http://localhost:8080";
        }
        return raw.endsWith("/") ? raw.substring(0, raw.length() - 1) : raw;
    }

    private String texto(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private BigDecimal extraerDecimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value)).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer extraerEntero(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private TipoPago extraerTipoPago(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return TipoPago.valueOf(String.valueOf(value).trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
