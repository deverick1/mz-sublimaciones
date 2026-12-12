package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record PackDigitalAdminResponse(
        Integer id,
        String nombre,
        String descripcion,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        String imagenPortadaUrl,
        String archivoDigitalKey,
        String archivoDigitalNombre,
        String archivoDigitalContentType,
        Long archivoDigitalTamanoBytes,
        boolean tieneArchivoDigital,
        boolean publicado,
        boolean activo
) {
}
