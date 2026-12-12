package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record CalculadoraConfigDto(
        BigDecimal costoMetroDtf,
        BigDecimal margenDtfPct,
        BigDecimal mermaDtfPct,
        Integer redondeoDtf,
        BigDecimal costoHojaA4Sublimacion,
        BigDecimal costoBajadaPlancha,
        BigDecimal margenSubTramo1Pct,
        BigDecimal margenSubTramo2Pct,
        BigDecimal margenSubTramo3Pct,
        Integer redondeoSublimacion
) {
}
