package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.TipoPago;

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
