package com.analista.mzsublimaciones.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Valida URLs de retorno para la app móvil (deep links) previniendo open-redirects
 * e inyección de cabeceras.
 */
@Component
public class MobileReturnUrlValidator {

    public static final String PRODUCTION_SCHEME = "mzsublimaciones";
    public static final String EXPO_GO_SCHEME = "exp";
    private static final Set<String> ESTADOS_PAGO_VALIDOS = Set.of("aprobado", "pendiente", "rechazado");

    private final boolean allowExpoGoRedirect;

    public MobileReturnUrlValidator(
            @Value("${app.mobile.allow-expo-go-redirect:false}") boolean allowExpoGoRedirect
    ) {
        this.allowExpoGoRedirect = allowExpoGoRedirect;
    }

    public String validarYNormalizar(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw badRequest("La URL de retorno móvil es obligatoria.");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > 512
                || trimmed.contains("\r")
                || trimmed.contains("\n")
                || trimmed.contains(" ")) {
            throw badRequest("La URL de retorno móvil contiene caracteres inválidos.");
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw badRequest("La URL de retorno móvil tiene un formato inválido.");
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        boolean schemeAllowed = PRODUCTION_SCHEME.equals(scheme)
                || (allowExpoGoRedirect && EXPO_GO_SCHEME.equals(scheme));
        if (!schemeAllowed) {
            throw badRequest("Esquema de retorno móvil no permitido.");
        }

        String host = uri.getHost();
        if (EXPO_GO_SCHEME.equals(scheme) && (host == null || host.isBlank())) {
            throw badRequest("La URL de retorno de Expo Go debe incluir host.");
        }

        return trimmed;
    }

    public String validarEstadoPago(String pagoEstado) {
        if (pagoEstado == null || pagoEstado.isBlank()) {
            throw badRequest("El estado de pago es obligatorio.");
        }
        String normalized = pagoEstado.trim().toLowerCase(Locale.ROOT);
        if (!ESTADOS_PAGO_VALIDOS.contains(normalized)) {
            throw badRequest("Estado de pago no permitido.");
        }
        return normalized;
    }

    public String construirUrlPuente(
            String appBaseUrl,
            String pagoEstado,
            Integer pedidoId,
            String rawMobileReturnUrl
    ) {
        String validReturnUrl = validarYNormalizar(rawMobileReturnUrl);
        String validEstado = validarEstadoPago(pagoEstado);
        String encodedRedirect = URLEncoder.encode(validReturnUrl, StandardCharsets.UTF_8);

        StringBuilder sb = new StringBuilder(appBaseUrl);
        sb.append("/app/pago-retorno?pago=").append(validEstado);
        if (pedidoId != null && pedidoId > 0) {
            sb.append("&pedidoId=").append(pedidoId);
        }
        sb.append("&redirect=").append(encodedRedirect);
        return sb.toString();
    }

    public String construirDestinoApp(
            String rawMobileReturnUrl,
            String pagoEstado,
            Integer pedidoId
    ) {
        String validReturnUrl = validarYNormalizar(rawMobileReturnUrl);
        String validEstado = validarEstadoPago(pagoEstado);
        char separator = validReturnUrl.contains("?") ? '&' : '?';

        StringBuilder sb = new StringBuilder(validReturnUrl);
        sb.append(separator).append("pago=").append(validEstado);
        if (pedidoId != null && pedidoId > 0) {
            sb.append("&pedidoId=").append(pedidoId);
        }
        return sb.toString();
    }

    private ResponseStatusException badRequest(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
