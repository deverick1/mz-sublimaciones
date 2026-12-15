package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.EstadoPedidoV3;

import java.time.LocalDateTime;

public record AlertaPedidoReposicionDto(
        Integer pedidoId,
        String codigo,
        EstadoPedidoV3 estadoV3,
        String clienteNombre,
        LocalDateTime fechaCreacion
) {
}
