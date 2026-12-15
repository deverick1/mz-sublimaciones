package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TecnicaEstampado;

import java.math.BigDecimal;

public record CalculadoraDimensionDto(
        Long id,
        TecnicaEstampado tecnica,
        String nombre,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal factorHojaA4,
        Integer bajadasPlancha,
        BigDecimal costoUnitario,
        BigDecimal precioTramo1,
        BigDecimal precioTramo2,
        BigDecimal precioTramo3
) {
}
