package com.analista.mzsublimaciones.Dto;

public record AuthResponse(String token, String nombre, String rol, boolean debeCambiarClave) {

    public AuthResponse(String token, String nombre, String rol) {
        this(token, nombre, rol, false);
    }
}