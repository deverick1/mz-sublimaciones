package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaInsumo;

import java.math.BigDecimal;

public record InsumoBaseResponse(
        Long id,
        String nombre,
        CategoriaInsumo categoria,
        String talle,
        String color,
        int stockActual,
        int stockMinimo,
        BigDecimal costoUnitario,
        boolean esConsumible,
        boolean activo
) {
}
