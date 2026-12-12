package com.analista.mzsublimaciones.dto.response;

public record AuthResponse(String token, String nombre, String rol, boolean debeCambiarClave) {

    public AuthResponse(String token, String nombre, String rol) {
        this(token, nombre, rol, false);
    }
}