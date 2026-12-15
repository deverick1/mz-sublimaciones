package com.analista.mzsublimaciones.dto.request;

import java.math.BigDecimal;
import java.util.List;

public record CalculadoraDtfPresupuestoRequest(
        BigDecimal costoMetroDtf,
        Integer cantidadPrendas,
        Integer cantidadBajadas,
        Boolean incluirCompraMinima,
        List<EstampaItem> estampas
) {
    public record EstampaItem(
            String lado,
            Long tarifaEstampadoId
    ) {
    }
}
