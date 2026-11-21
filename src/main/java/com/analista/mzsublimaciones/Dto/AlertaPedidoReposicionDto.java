package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.EstadoPedidoV3;

import java.time.LocalDateTime;

public record AlertaPedidoReposicionDto(
        Integer pedidoId,
        String codigo,
        EstadoPedidoV3 estadoV3,
        String clienteNombre,
        LocalDateTime fechaCreacion
) {
}
