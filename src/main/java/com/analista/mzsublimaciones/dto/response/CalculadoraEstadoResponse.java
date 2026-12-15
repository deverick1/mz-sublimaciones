package com.analista.mzsublimaciones.dto.response;

import java.util.List;

public record CalculadoraEstadoResponse(
        CalculadoraConfigDto config,
        List<CalculadoraDimensionDto> dimensiones,
        List<TarifaEstampadoAdminDto> tarifasDtf
) {
}
