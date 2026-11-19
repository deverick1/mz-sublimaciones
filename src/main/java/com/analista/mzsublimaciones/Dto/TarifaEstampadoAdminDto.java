package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.math.BigDecimal;

public record TarifaEstampadoAdminDto(
        Long id,
        TecnicaEstampado tecnica,
        String nombreEstampa,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal costoInsumoTotal,
        BigDecimal precioTramo1,
        BigDecimal precioTramo2,
        BigDecimal precioTramo3,
        boolean activo
) {
}
