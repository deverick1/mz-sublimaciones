package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;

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
