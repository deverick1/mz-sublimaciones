package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.EstadoPedidoV3;

public record CambiarEstadoTallerRequest(
        EstadoPedidoV3 nuevoEstado,
        String motivo
) {
}
