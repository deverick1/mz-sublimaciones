package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaInsumo;

import java.math.BigDecimal;

public record InsumoBaseRequest(
        String nombre,
        CategoriaInsumo categoria,
        String talle,
        String color,
        Integer stockActual,
        Integer stockMinimo,
        BigDecimal costoUnitario,
        Boolean esConsumible,
        Boolean activo
) {
}
