package com.analista.mzsublimaciones.Dto;

import java.util.List;

public record CalculadoraEstadoResponse(
        CalculadoraConfigDto config,
        List<CalculadoraDimensionDto> dimensiones,
        List<TarifaEstampadoAdminDto> tarifasDtf
) {
}
