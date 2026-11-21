package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PedidoRentabilidadDto(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String clienteNombre,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaNeta,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        LocalDateTime fechaCreacion
) {
}
