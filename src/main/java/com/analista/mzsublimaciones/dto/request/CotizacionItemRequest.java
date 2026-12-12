package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.TecnicaEstampado;

public record CotizacionItemRequest(
        Integer productoId,
        Long tarifaEstampadoId,
        Long insumoBaseId,
        TecnicaEstampado tecnica,
        Integer cantidad,
        String talle,
        String color
) {
}
