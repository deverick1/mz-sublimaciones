package com.analista.mzsublimaciones.Dto;

import java.math.BigDecimal;

public record CotizacionItemInterno(
        CotizacionItemPublicoDto publico,
        BigDecimal costoUnitarioAplicado,
        BigDecimal costoSubtotal
) {
}
