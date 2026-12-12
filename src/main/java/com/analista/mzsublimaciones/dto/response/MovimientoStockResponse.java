package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TipoMovimientoStock;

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
