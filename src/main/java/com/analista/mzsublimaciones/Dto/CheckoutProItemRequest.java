package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.util.List;

public record CheckoutProItemRequest(
        Integer productoId,
        Long tarifaEstampadoId,
        Long insumoBaseId,
        TecnicaEstampado tecnica,
        Integer cantidad,
        String talle,
        String color,
        String notasDiseno,
        List<CheckoutArchivoRequest> archivos
) {
}
