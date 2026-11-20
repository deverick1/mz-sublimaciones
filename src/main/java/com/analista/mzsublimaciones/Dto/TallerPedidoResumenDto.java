package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TallerPedidoResumenDto(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        String clienteNombre,
        String formaEntrega,
        BigDecimal total,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean habilitadoParaEntrega,
        boolean requiereReposicion,
        boolean stockDescontado,
        int cantidadItems,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaInicioProduccion
) {
}
