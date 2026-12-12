package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record SaldoPreferenciaResponse(
        Integer pedidoId,
        String codigo,
        BigDecimal saldoPendiente,
        String preferenceId,
        String initPoint
) {
}
