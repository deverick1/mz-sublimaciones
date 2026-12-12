package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record CalculadoraDtfEstampaLineaDto(
        String lado,
        Long tarifaEstampadoId,
        String nombreEstampa,
        String medidaCm,
        String anchoCm,
        String largoCm,
        int cantidad,
        BigDecimal metrosDtfParcial,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {
}
