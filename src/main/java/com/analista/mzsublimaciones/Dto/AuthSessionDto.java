package com.analista.mzsublimaciones.Dto;

public record AuthSessionDto(
        Long id,
        String nombre,
        String email,
        String rol,
        boolean activo
) {
}
