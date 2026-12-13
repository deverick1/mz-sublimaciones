package com.analista.mzsublimaciones.model;

public record PedidoNotificacionEvent(
        Integer pedidoId,
        TipoNotificacionEmail tipo
) {
}
