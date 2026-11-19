package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TipoMovimientoStock;

import java.time.LocalDateTime;

public record MovimientoStockResponse(
        Long id,
        Long insumoBaseId,
        TipoMovimientoStock tipo,
        int cantidadDelta,
        int stockResultante,
        String motivo,
        String usuarioEmail,
        LocalDateTime fecha
) {
}
