package com.analista.mzsublimaciones.Dto;

import java.math.BigDecimal;

public record PackDigitalAdminRequest(
        String nombre,
        String descripcion,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        Boolean publicado
) {
}
