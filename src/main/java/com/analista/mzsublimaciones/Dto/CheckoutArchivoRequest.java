package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CaraDiseno;

public record CheckoutArchivoRequest(
        CaraDiseno cara,
        String storageKey,
        String nombreOriginal,
        String contentType,
        Long tamanoBytes
) {
}
