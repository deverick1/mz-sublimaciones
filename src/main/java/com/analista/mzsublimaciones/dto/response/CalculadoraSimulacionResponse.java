package com.analista.mzsublimaciones.dto.response;

import java.util.List;

public record CalculadoraSimulacionResponse(
        CalculadoraConfigDto configSimulada,
        List<CalculadoraSimulacionItemDto> items
) {
}
