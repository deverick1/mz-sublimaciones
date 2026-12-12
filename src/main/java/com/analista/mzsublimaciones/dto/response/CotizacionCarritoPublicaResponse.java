package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TramoSublimacion;

import java.math.BigDecimal;
import java.util.List;

public record CotizacionCarritoPublicaResponse(
        List<CotizacionItemPublicoDto> items,
        int cantidadTotalUnidades,
        int cantidadSublimacionTotal,
        TramoSublimacion tramoSublimacionAplicado,
        int faltanParaSiguienteTramo,
        TramoSublimacion siguienteTramoSublimacion,
        String mensajeProgresoSublimacion,
        BigDecimal ahorroTotalSublimacion,
        BigDecimal total,
        BigDecimal montoSena50,
        BigDecimal saldoRestanteConSena50
) {
}
