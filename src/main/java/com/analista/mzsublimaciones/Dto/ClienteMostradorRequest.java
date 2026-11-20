package com.analista.mzsublimaciones.Dto;

public record ClienteMostradorRequest(
        String nombre,
        String apellido,
        String telefono,
        String email,
        String direccion
) {
}
