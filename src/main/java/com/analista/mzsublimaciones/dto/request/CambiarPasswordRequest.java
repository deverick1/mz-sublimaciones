package com.analista.mzsublimaciones.dto.request;

public record CambiarPasswordRequest(
        String actual,
        String nueva
) {
}