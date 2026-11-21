package com.analista.mzsublimaciones.Dto;

import java.math.BigDecimal;

public record DesgloseCanalDto(
        String canal,
        int cantidadPedidos,
        BigDecimal facturado,
        BigDecimal costo,
        BigDecimal gananciaNeta
) {
}
