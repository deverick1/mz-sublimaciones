package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TecnicaEstampado;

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
