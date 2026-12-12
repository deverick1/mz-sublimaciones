package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record DesgloseCanalDto(
        String canal,
        int cantidadPedidos,
        BigDecimal facturado,
        BigDecimal costo,
        BigDecimal gananciaNeta
) {
}
