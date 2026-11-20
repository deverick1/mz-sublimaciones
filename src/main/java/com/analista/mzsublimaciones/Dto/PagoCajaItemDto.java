package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TipoPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoCajaItemDto(
        Integer pagoId,
        BigDecimal monto,
        String metodo,
        TipoPago tipoPago,
        String canalRecepcion,
        String referenciaComprobante,
        Long registradoPorId,
        LocalDateTime fechaHora
) {
}
