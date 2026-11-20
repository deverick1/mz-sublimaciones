package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.MetodoPago;
import com.analista.mzsublimaciones.Model.TipoPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CobroSaldoResponse(
        Integer pagoId,
        Integer pedidoId,
        String codigoPedido,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        BigDecimal total,
        BigDecimal montoCobrado,
        BigDecimal montoPagadoAcumulado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean descargasHabilitadas,
        boolean habilitadoParaEntrega,
        MetodoPago metodo,
        TipoPago tipoPago,
        Long registradoPorId,
        String registradoPorNombre,
        String referenciaComprobante,
        LocalDateTime fechaHora
) {
}
