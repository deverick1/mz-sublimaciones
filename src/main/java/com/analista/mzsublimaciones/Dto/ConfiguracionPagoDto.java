package com.analista.mzsublimaciones.Dto;

public record ConfiguracionPagoDto(
        String titular,
        String alias,
        String cbu,
        String banco,
        String whatsappComprobante,
        String instruccionesExtra
) {
}
