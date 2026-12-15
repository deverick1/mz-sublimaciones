package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record ResumenFinancieroV3Dto(
        BigDecimal totalFacturado,
        BigDecimal totalCostoInsumos,
        BigDecimal gananciaNetaReal,
        BigDecimal margenPorcentual,
        BigDecimal totalCobrado,
        BigDecimal totalSaldoPendiente,
        int cantidadPedidosActivos
) {
}
