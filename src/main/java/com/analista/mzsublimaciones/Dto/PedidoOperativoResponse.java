package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PedidoOperativoResponse(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        Integer clienteId,
        String clienteNombre,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaEstimada,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean requiereReposicion,
        boolean stockDescontado,
        Long registradoPorId,
        List<PedidoOperativoItemDto> items
) {
}
