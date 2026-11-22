package com.analista.mzsublimaciones.Dto;

import java.util.List;

public record CalculadoraSimulacionResponse(
        CalculadoraConfigDto configSimulada,
        List<CalculadoraSimulacionItemDto> items
) {
}
