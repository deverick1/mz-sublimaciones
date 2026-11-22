package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CaraDiseno;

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
        Integer dpiCalculado
) {
    public CheckoutArchivoRequest(
            CaraDiseno cara,
            String storageKey,
            String nombreOriginal,
            String contentType,
            Long tamanoBytes
    ) {
        this(cara, storageKey, nombreOriginal, contentType, tamanoBytes, null, null, null, null, null, null);
    }
}
