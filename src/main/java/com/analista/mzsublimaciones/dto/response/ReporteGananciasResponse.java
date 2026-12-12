package com.analista.mzsublimaciones.dto.response;

import java.time.LocalDate;
import java.util.List;

public record ReporteGananciasResponse(
        LocalDate desde,
        LocalDate hasta,
        ResumenFinancieroV3Dto resumen,
        List<DesgloseMetricaDto> desglosePorTecnica,
        List<DesgloseCanalDto> desglosePorCanal,
        List<PedidoRentabilidadDto> pedidos
) {
}
