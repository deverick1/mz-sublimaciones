package com.analista.mzsublimaciones.Dto;

public record CambiarPasswordRequest(
        String actual,
        String nueva
) {
}