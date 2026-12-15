package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TecnicaEstampado;

import java.math.BigDecimal;

public record CalculadoraSimulacionItemDto(
        Long id,
        TecnicaEstampado tecnica,
        String nombre,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal costoActual,
        BigDecimal costoNuevo,
        BigDecimal precioTramo1Actual,
        BigDecimal precioTramo1Nuevo,
        BigDecimal precioTramo2Actual,
        BigDecimal precioTramo2Nuevo,
        BigDecimal precioTramo3Actual,
        BigDecimal precioTramo3Nuevo,
        BigDecimal gananciaTramo1Nueva
) {
}
