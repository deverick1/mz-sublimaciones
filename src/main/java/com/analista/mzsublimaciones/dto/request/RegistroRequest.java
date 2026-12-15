package com.analista.mzsublimaciones.dto.request;

public record RegistroRequest(
        String nombre,
        String apellido,
        String email,
        String telefono,
        String password
) {
    public RegistroRequest(String nombre, String email, String password) {
        this(nombre, "", email, "", password);
    }
}
