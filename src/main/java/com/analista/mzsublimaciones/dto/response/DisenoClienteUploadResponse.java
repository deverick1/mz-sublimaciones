package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CaraDiseno;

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
