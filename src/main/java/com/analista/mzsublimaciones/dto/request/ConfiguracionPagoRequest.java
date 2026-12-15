package com.analista.mzsublimaciones.dto.request;

public record ConfiguracionPagoRequest(
        String titular,
        String alias,
        String cbu,
        String banco,
        String whatsappComprobante,
        String instruccionesExtra
) {
}
