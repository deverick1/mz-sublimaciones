package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.MetodoPago;

import java.math.BigDecimal;

public record CobrarSaldoCajaRequest(
        Integer pedidoId,
        BigDecimal monto,
        MetodoPago metodo,
        String referenciaComprobante
) {
}
