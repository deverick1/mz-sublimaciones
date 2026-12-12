package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;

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
