package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.EstadoPedidoV3;

public record CambiarEstadoTallerRequest(
        EstadoPedidoV3 nuevoEstado,
        String motivo
) {
}
