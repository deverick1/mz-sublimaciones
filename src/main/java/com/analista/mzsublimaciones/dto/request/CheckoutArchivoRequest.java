package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.CaraDiseno;

import java.math.BigDecimal;

public record CheckoutArchivoRequest(
        CaraDiseno cara,
        String storageKey,
        String nombreOriginal,
        String contentType,
        Long tamanoBytes,
        BigDecimal posXPct,
        BigDecimal posYPct,
        BigDecimal anguloGrados,
        BigDecimal anchoCm,
        BigDecimal altoCm,
        Integer dpiCalculado,
        String previewStorageKey
) {
    public CheckoutArchivoRequest(
            CaraDiseno cara,
            String storageKey,
            String nombreOriginal,
            String contentType,
            Long tamanoBytes
    ) {
        this(cara, storageKey, nombreOriginal, contentType, tamanoBytes, null, null, null, null, null, null, null);
    }

    public CheckoutArchivoRequest(
            CaraDiseno cara,
            String storageKey,
            String nombreOriginal,
            String contentType,
            Long tamanoBytes,
            BigDecimal posXPct,
            BigDecimal posYPct,
            BigDecimal anguloGrados,
            BigDecimal anchoCm,
            BigDecimal altoCm,
            Integer dpiCalculado
    ) {
        this(cara, storageKey, nombreOriginal, contentType, tamanoBytes,
                posXPct, posYPct, anguloGrados, anchoCm, altoCm, dpiCalculado, null);
    }
}
