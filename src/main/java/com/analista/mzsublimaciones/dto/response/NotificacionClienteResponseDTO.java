package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.EstadoPedidoV3;

import java.time.LocalDateTime;

public record NotificacionClienteResponseDTO(
        Long id,
        Integer pedidoId,
        String numeroPedido,
        EstadoPedidoV3 estadoAnterior,
        EstadoPedidoV3 estadoNuevo,
        String estadoNuevoEtiqueta,
        String titulo,
        String mensaje,
        boolean leida,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaLectura
) {
}
