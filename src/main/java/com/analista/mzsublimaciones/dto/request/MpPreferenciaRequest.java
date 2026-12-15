package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.TipoPago;

import java.math.BigDecimal;

public record MpPreferenciaRequest(
        Integer pedidoId,
        String codigoPedido,
        String titulo,
        BigDecimal monto,
        TipoPago tipoPago,
        String payerNombre,
        String payerEmail,
        String mobileReturnUrl
) {
    public MpPreferenciaRequest(
            Integer pedidoId,
            String codigoPedido,
            String titulo,
            BigDecimal monto,
            TipoPago tipoPago,
            String payerNombre,
            String payerEmail
    ) {
        this(pedidoId, codigoPedido, titulo, monto, tipoPago, payerNombre, payerEmail, null);
    }
}
