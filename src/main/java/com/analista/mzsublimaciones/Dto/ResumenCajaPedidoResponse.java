package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.EstadoPedidoV3;

import java.math.BigDecimal;
import java.util.List;

public record ResumenCajaPedidoResponse(
        Integer pedidoId,
        String codigoPedido,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        BigDecimal total,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean habilitadoParaEntrega,
        List<PagoCajaItemDto> pagos
) {
}
