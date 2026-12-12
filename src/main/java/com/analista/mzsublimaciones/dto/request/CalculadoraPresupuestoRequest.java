package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.TecnicaEstampado;

import java.util.List;

public record CalculadoraPresupuestoRequest(
        TecnicaEstampado tecnica,
        List<Item> items
) {
    public record Item(
            Long dimensionId,
            Integer cantidad
    ) {
    }
}
