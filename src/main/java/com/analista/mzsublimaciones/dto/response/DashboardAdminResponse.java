package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record DashboardAdminResponse(
        LocalDate desde,
        LocalDate hasta,
        ResumenFinancieroV3Dto resumenFinanciero,
        List<DesgloseMetricaDto> desglosePorTecnica,
        List<DesgloseCanalDto> desglosePorCanal,
        Map<String, BigDecimal> cobrosPorMetodo,
        ResumenOperativoTallerDto operativo,
        CentroAlertasStockDto alertasStock
) {
}
