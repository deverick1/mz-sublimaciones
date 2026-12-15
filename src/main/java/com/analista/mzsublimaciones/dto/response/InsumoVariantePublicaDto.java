package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CategoriaInsumo;

public record InsumoVariantePublicaDto(
        Long id,
        String nombre,
        CategoriaInsumo categoria,
        String talle,
        String color,
        boolean disponibleBajoProduccion
) {
}
