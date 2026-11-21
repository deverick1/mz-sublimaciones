package com.analista.mzsublimaciones.Dto;

import java.math.BigDecimal;

public record DesgloseMetricaDto(
        String clave,
        int cantidadUnidades,
        BigDecimal facturado,
        BigDecimal costo,
        BigDecimal gananciaNeta
) {
}
