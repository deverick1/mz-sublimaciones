package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PedidoOperativoItemDto(
        Integer itemId,
        Integer productoId,
        String nombreProducto,
        TecnicaEstampado tecnicaAplicada,
        String talle,
        String color,
        int cantidad,
        BigDecimal precioUnitarioAplicado,
        BigDecimal costoUnitarioAplicado,
        BigDecimal subtotal,
        boolean descargaHabilitada
) {
}
