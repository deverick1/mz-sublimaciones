package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.TipoNotificacionEmail;

public record PedidoNotificacionEvent(
        Integer pedidoId,
        TipoNotificacionEmail tipo
) {
}
