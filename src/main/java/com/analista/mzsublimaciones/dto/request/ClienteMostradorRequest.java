package com.analista.mzsublimaciones.dto.request;

public record ClienteMostradorRequest(
        String nombre,
        String apellido,
        String telefono,
        String email,
        String direccion
) {
}
