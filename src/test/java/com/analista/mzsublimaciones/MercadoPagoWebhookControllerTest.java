package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.MercadoPagoWebhookController;
import com.analista.mzsublimaciones.Dto.MpPagoDetalle;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Service.MercadoPagoCheckoutProClient;
import com.analista.mzsublimaciones.Service.MercadoPagoWebhookService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.stream.Stream;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit controller test suite for {@link MercadoPagoWebhookController} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-04 and RNF03 (HMAC-SHA256 verification and replay protection) of [M05].
 */
class MercadoPagoWebhookControllerTest {

    private static final String TEST_SECRET = "mp-webhook-secret-test-2026";

    @Test
    @DisplayName("CA-04 / RNF03: Responde 503 SERVICE_UNAVAILABLE si MERCADOPAGO_WEBHOOK_SECRET está vacío")
    void shouldReturnServiceUnavailable_whenWebhookSecretIsMissing() throws Exception {
        // ARRANGE
        MercadoPagoCheckoutProClient mpClient = mock(MercadoPagoCheckoutProClient.class);
        MercadoPagoWebhookService webhookService = mock(MercadoPagoWebhookService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new MercadoPagoWebhookController(mpClient, webhookService, "")
        ).build();

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/publico/mercadopago/webhook")
                        .param("type", "payment")
                        .param("data.id", "987654321")
        );

        // ASSERT
        result.andExpect(status().isServiceUnavailable());
        verifyNoInteractions(mpClient, webhookService);
    }

    @ParameterizedTest(name = "CA-04 / RNF03: {0} responde 401 UNAUTHORIZED")
    @MethodSource("invalidSignatureHeadersProvider")
    @DisplayName("CA-04 / RNF03: Rechaza con 401 UNAUTHORIZED firmas faltantes, manipuladas o expiradas")
    void shouldReturnUnauthorized_whenSignatureIsMissingInvalidOrExpired(
            String escenario,
            String signatureHeader,
            String requestIdHeader
    ) throws Exception {
        // ARRANGE
        MercadoPagoCheckoutProClient mpClient = mock(MercadoPagoCheckoutProClient.class);
        MercadoPagoWebhookService webhookService = mock(MercadoPagoWebhookService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new MercadoPagoWebhookController(mpClient, webhookService, TEST_SECRET)
        ).build();

        MockHttpServletRequestBuilder request = post("/api/publico/mercadopago/webhook")
                .param("type", "payment")
                .param("data.id", "987654321");
        if (signatureHeader != null) {
            request.header("x-signature", signatureHeader);
        }
        if (requestIdHeader != null) {
            request.header("x-request-id", requestIdHeader);
        }

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
        verifyNoInteractions(mpClient, webhookService);
    }

    static Stream<Arguments> invalidSignatureHeadersProvider() {
        long nowSeconds = System.currentTimeMillis() / 1000L;
        long expiredSeconds = nowSeconds - 600L;
        String validReqId = "req-12345";

        return Stream.of(
                Arguments.of("sin header x-signature", null, validReqId),
                Arguments.of("sin header x-request-id", firmarHmac("987654321", validReqId, nowSeconds), null),
                Arguments.of("hmac v1 manipulado", "ts=" + nowSeconds + ",v1=deadbeef00112233", validReqId),
                Arguments.of("timestamp ts expirado (> 5 minutos)", firmarHmac("987654321", validReqId, expiredSeconds), validReqId)
        );
    }

    @Test
    @DisplayName("CA-04 / RNF03: Firma HMAC válida por query param consulta MP y delega procesamiento al servicio")
    void shouldAcceptValidSignedPaymentFromQueryParamAndDelegateToService_whenSignatureMatches() throws Exception {
        // ARRANGE
        MercadoPagoCheckoutProClient mpClient = mock(MercadoPagoCheckoutProClient.class);
        MercadoPagoWebhookService webhookService = mock(MercadoPagoWebhookService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new MercadoPagoWebhookController(mpClient, webhookService, TEST_SECRET)
        ).build();

        long nowSeconds = System.currentTimeMillis() / 1000L;
        String requestId = "req-query-ok";
        String firma = firmarHmac("987654321", requestId, nowSeconds);
        MpPagoDetalle detalle = new MpPagoDetalle(
                "987654321",
                "approved",
                "accredited",
                new BigDecimal("15000.00"),
                "200",
                200,
                TipoPago.SENA_50
        );
        when(mpClient.consultarPago("987654321")).thenReturn(detalle);

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/publico/mercadopago/webhook")
                        .param("type", "payment")
                        .param("data.id", "987654321")
                        .header("x-signature", firma)
                        .header("x-request-id", requestId)
        );

        // ASSERT
        result.andExpect(status().isOk());
        verify(mpClient).consultarPago("987654321");
        verify(webhookService).procesarNotificacionPago(detalle);
    }

    @Test
    @DisplayName("CA-04 / RNF03: Soporta webhook en cuerpo JSON cuando data.id viene en payload")
    void shouldAcceptValidSignedPaymentFromJsonBodyAndDelegateToService_whenQueryParamOmitted() throws Exception {
        // ARRANGE
        MercadoPagoCheckoutProClient mpClient = mock(MercadoPagoCheckoutProClient.class);
        MercadoPagoWebhookService webhookService = mock(MercadoPagoWebhookService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new MercadoPagoWebhookController(mpClient, webhookService, TEST_SECRET)
        ).build();

        long nowSeconds = System.currentTimeMillis() / 1000L;
        String requestId = "req-json-ok";
        String firma = firmarHmac("987654321", requestId, nowSeconds);
        MpPagoDetalle detalle = new MpPagoDetalle(
                "987654321",
                "approved",
                "accredited",
                new BigDecimal("20000.00"),
                "201",
                201,
                TipoPago.TOTAL_100
        );
        when(mpClient.consultarPago("987654321")).thenReturn(detalle);

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/publico/mercadopago/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"payment\",\"data\":{\"id\":\"987654321\"}}")
                        .header("x-signature", firma)
                        .header("x-request-id", requestId)
        );

        // ASSERT
        result.andExpect(status().isOk());
        verify(mpClient).consultarPago("987654321");
        verify(webhookService).procesarNotificacionPago(detalle);
    }

    @Test
    @DisplayName("CA-04: Tópico distinto a payment responde 200 OK sin consultar API de Mercado Pago")
    void shouldAcknowledgeWithOkWithoutConsultingMp_whenNotificationTopicIsNotPayment() throws Exception {
        // ARRANGE
        MercadoPagoCheckoutProClient mpClient = mock(MercadoPagoCheckoutProClient.class);
        MercadoPagoWebhookService webhookService = mock(MercadoPagoWebhookService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new MercadoPagoWebhookController(mpClient, webhookService, TEST_SECRET)
        ).build();

        long nowSeconds = System.currentTimeMillis() / 1000L;
        String requestId = "req-merchant-order";
        String firma = firmarHmac("555", requestId, nowSeconds);

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/publico/mercadopago/webhook")
                        .param("type", "merchant_order")
                        .param("data.id", "555")
                        .header("x-signature", firma)
                        .header("x-request-id", requestId)
        );

        // ASSERT
        result.andExpect(status().isOk());
        verifyNoInteractions(mpClient, webhookService);
    }

    private static String firmarHmac(String dataId, String requestId, long tsSeconds) {
        try {
            String manifiesto = "id:" + dataId + ";request-id:" + requestId + ";ts:" + tsSeconds + ";";
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8));
            return "ts=" + tsSeconds + ",v1=" + HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo firmar el test HMAC-SHA256", e);
        }
    }
}
