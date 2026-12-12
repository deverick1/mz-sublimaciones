package com.analista.mzsublimaciones.dto.response;

import java.math.BigDecimal;

public record ClienteDescargaDto(
        Integer detalleId,
        Integer pedidoId,
        Integer productoId,
        String nombrePack,
        String imagenPortadaUrl,
        String archivoNombre,
        Long archivoTamanoBytes,
        String estadoPedido,
        BigDecimal totalPedido,
        BigDecimal saldoPendiente,
        boolean descargaHabilitada,
        String descargaUrl,
        int descargasRealizadas
) {
}
