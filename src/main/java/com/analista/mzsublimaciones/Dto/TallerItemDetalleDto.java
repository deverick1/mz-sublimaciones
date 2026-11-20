package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TallerItemDetalleDto(
        Integer itemId,
        Integer productoId,
        String nombreProducto,
        TecnicaEstampado tecnicaAplicada,
        String talle,
        String color,
        int cantidad,
        String notasDiseno,
        BigDecimal precioUnitarioAplicado,
        BigDecimal costoUnitarioAplicado,
        BigDecimal subtotal,
        boolean descargaHabilitada,
        List<TallerArchivoDto> archivos
) {
}
