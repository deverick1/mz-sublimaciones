package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record CotizacionItemInterno(
        CotizacionItemPublicoDto publico,
        BigDecimal costoUnitarioAplicado,
        BigDecimal costoSubtotal
) {
}
