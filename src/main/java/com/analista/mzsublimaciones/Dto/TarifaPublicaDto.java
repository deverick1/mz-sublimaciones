package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.math.BigDecimal;

public record TarifaPublicaDto(
        Long id,
        TecnicaEstampado tecnica,
        String nombreEstampa,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal precioTramo1,
        BigDecimal precioTramo2,
        BigDecimal precioTramo3
) {
}
