package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.EstadoPedidoV3;

public record PedidoEstadoCambiadoEvent(
        Integer pedidoId,
        EstadoPedidoV3 estadoAnterior,
        EstadoPedidoV3 estadoNuevo
) {
}
