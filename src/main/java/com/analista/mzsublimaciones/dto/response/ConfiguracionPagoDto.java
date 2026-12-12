package com.analista.mzsublimaciones.dto.response;

public record ConfiguracionPagoDto(
        String titular,
        String alias,
        String cbu,
        String banco,
        String whatsappComprobante,
        String instruccionesExtra
) {
}
