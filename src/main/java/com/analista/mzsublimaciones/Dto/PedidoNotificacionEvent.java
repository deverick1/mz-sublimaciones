package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.TipoNotificacionEmail;

public record PedidoNotificacionEvent(
        Integer pedidoId,
        TipoNotificacionEmail tipo
) {
}
