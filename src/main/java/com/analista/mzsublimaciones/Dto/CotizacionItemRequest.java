package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;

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
