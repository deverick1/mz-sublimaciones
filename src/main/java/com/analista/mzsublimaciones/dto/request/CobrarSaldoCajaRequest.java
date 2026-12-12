package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.MetodoPago;

import java.math.BigDecimal;

public record CobrarSaldoCajaRequest(
        Integer pedidoId,
        BigDecimal monto,
        MetodoPago metodo,
        String referenciaComprobante
) {
}
