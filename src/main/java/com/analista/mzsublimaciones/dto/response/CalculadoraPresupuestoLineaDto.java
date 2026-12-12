package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record CalculadoraPresupuestoLineaDto(
        Long dimensionId,
        String nombre,
        String medidaCm,
        int cantidad,
        BigDecimal consumoParcial,
        BigDecimal costoUnitario,
        BigDecimal precioUnitarioAplicado,
        BigDecimal costoSubtotal,
        BigDecimal precioSubtotal
) {
}
