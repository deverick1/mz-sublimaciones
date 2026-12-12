package com.analista.mzsublimaciones.dto.request;

import java.math.BigDecimal;

public record PackDigitalAdminRequest(
        String nombre,
        String descripcion,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        Boolean publicado
) {
}
