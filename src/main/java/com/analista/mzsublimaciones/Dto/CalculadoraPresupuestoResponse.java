package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.math.BigDecimal;
import java.util.List;

public record CalculadoraPresupuestoResponse(
        TecnicaEstampado tecnica,
        String tramoAplicado,
        int cantidadTotalEstampas,
        BigDecimal metrosDtfTotales,
        BigDecimal hojasA4Totales,
        int bajadasPlanchaTotales,
        BigDecimal costoTotal,
        BigDecimal precioTotal,
        BigDecimal gananciaNeta,
        BigDecimal margenRealPct,
        BigDecimal montoSena50,
        List<CalculadoraPresupuestoLineaDto> lineas,
        String resumenWhatsapp
) {
}
