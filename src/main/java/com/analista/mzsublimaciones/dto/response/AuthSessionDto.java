package com.analista.mzsublimaciones.dto.response;

public record AuthSessionDto(
        Long id,
        String nombre,
        String email,
        String rol,
        boolean activo
) {
}
