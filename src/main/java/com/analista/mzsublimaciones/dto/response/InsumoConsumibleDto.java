package com.analista.mzsublimaciones.dto.response;

public record InsumoConsumibleDto(
        Long id,
        String nombre,
        String talle,
        String color,
        int stockActual,
        int stockMinimo
) {
}
