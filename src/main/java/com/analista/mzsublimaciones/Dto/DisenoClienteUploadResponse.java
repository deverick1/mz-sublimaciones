package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CaraDiseno;

public record DisenoClienteUploadResponse(
        String storageKey,
        String clave,
        CaraDiseno cara,
        String nombreOriginal,
        String nombre,
        String contentType,
        long tamanoBytes
) {
}
