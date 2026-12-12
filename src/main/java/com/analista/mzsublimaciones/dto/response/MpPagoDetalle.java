package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TipoPago;

import java.math.BigDecimal;

public record MpPagoDetalle(
        String mpPaymentId,
        String status,
        String statusDetail,
        BigDecimal transactionAmount,
        String externalReference,
        Integer metadataPedidoId,
        TipoPago metadataTipoPago
) {
}
