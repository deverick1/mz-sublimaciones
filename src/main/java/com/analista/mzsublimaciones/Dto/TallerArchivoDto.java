package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CaraDiseno;

public record TallerArchivoDto(
        Long archivoId,
        CaraDiseno cara,
        String nombreOriginal,
        String contentType,
        Long tamanoBytes,
        String storageKey,
        String descargaUrl
) {
}
