package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.TipoPago;

import java.math.BigDecimal;

public record CheckoutProResponse(
        Integer pedidoId,
        String codigo,
        EstadoPedidoV3 estadoV3,
        BigDecimal total,
        BigDecimal montoACobrar,
        TipoPago tipoPago,
        String preferenceId,
        String initPoint
) {
}
