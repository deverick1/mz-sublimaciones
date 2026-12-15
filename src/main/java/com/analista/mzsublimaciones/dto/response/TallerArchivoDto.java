package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CaraDiseno;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TallerArchivoDto(
        Long archivoId,
        CaraDiseno cara,
        String nombreOriginal,
        String contentType,
        Long tamanoBytes,
        String storageKey,
        String descargaUrl,
        BigDecimal posXPct,
        BigDecimal posYPct,
        BigDecimal anguloGrados,
        BigDecimal anchoCm,
        BigDecimal altoCm,
        Integer dpiCalculado,
        String previewStorageKey,
        String previewDescargaUrl
) {
    public TallerArchivoDto(
            Long archivoId,
            CaraDiseno cara,
            String nombreOriginal,
            String contentType,
            Long tamanoBytes,
            String storageKey,
            String descargaUrl
    ) {
        this(archivoId, cara, nombreOriginal, contentType, tamanoBytes, storageKey, descargaUrl,
                null, null, null, null, null, null, null, null);
    }

    public TallerArchivoDto(
            Long archivoId,
            CaraDiseno cara,
            String nombreOriginal,
            String contentType,
            Long tamanoBytes,
            String storageKey,
            String descargaUrl,
            BigDecimal posXPct,
            BigDecimal posYPct,
            BigDecimal anguloGrados,
            BigDecimal anchoCm,
            BigDecimal altoCm,
            Integer dpiCalculado
    ) {
        this(archivoId, cara, nombreOriginal, contentType, tamanoBytes, storageKey, descargaUrl,
                posXPct, posYPct, anguloGrados, anchoCm, altoCm, dpiCalculado, null, null);
    }
}
