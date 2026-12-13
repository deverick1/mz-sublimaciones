package com.analista.mzsublimaciones.model;

public record PedidoEstadoCambiadoEvent(
        Integer pedidoId,
        EstadoPedidoV3 estadoAnterior,
        EstadoPedidoV3 estadoNuevo
) {
}
