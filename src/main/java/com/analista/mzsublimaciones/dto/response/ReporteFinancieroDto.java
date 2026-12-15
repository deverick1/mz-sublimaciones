package com.analista.mzsublimaciones.dto.response;

import java.util.List;
import java.util.Map;

public record ReporteFinancieroDto(
        double totalIngresos,
        double totalSenias,
        double totalPendiente,
        double totalFacturado,
        Map<String, Double> cobrosPorMetodo,
        List<PeriodoVentaDto> ventasDiarias,
        List<PeriodoVentaDto> ventasSemanales,
        List<PeriodoVentaDto> ventasMensuales
) {
    public record PeriodoVentaDto(String label, double monto) {}
}
