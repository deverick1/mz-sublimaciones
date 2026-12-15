package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record CotizacionCarritoInterna(
        List<CotizacionItemInterno> items,
        CotizacionCarritoPublicaResponse resumenPublico,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaEstimada,
        BigDecimal montoSena50,
        BigDecimal saldoRestanteConSena50
) {
}
