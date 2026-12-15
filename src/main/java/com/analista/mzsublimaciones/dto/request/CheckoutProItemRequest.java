package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.TecnicaEstampado;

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
