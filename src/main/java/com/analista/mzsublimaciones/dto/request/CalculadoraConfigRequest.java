package com.analista.mzsublimaciones.dto.request;

import java.math.BigDecimal;

public record CalculadoraConfigRequest(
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
