package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TipoPago;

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
