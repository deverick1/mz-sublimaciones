package com.analista.mzsublimaciones.Dto;

public record InsumoConsumibleDto(
        Long id,
        String nombre,
        String talle,
        String color,
        int stockActual,
        int stockMinimo
) {
}
