package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaInsumo;

public record InsumoVariantePublicaDto(
        Long id,
        String nombre,
        CategoriaInsumo categoria,
        String talle,
        String color,
        boolean disponibleBajoProduccion
) {
}
