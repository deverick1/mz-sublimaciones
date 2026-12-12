package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record CalculadoraDtfPresupuestoResponse(
        BigDecimal costoMetroDtf,
        int cantidadPrendas,
        int cantidadBajadas,
        BigDecimal costoBajadaUnitario,
        boolean incluirCompraMinima,
        BigDecimal montoCompraMinima,
        BigDecimal subtotalEstampasPorPrenda,
        BigDecimal subtotalEstampasTotal,
        BigDecimal subtotalBajadasPorPrenda,
        BigDecimal subtotalBajadasTotal,
        BigDecimal precioPorPrenda,
        BigDecimal totalGeneral,
        BigDecimal metrosDtfTotales,
        BigDecimal costoInsumoDtf,
        BigDecimal montoSena50,
        List<CalculadoraDtfEstampaLineaDto> estampas,
        String resumenWhatsapp
) {
}
