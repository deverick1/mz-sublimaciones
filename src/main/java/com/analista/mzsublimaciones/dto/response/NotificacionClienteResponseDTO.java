package com.analista.mzsublimaciones.dto.response;

import java.time.LocalDateTime;

public record NotificacionClienteResponseDTO(
        Long id,
        Integer pedidoId,
        String numeroPedido,
        String estadoAnterior,
        String estadoNuevo,
        String estadoNuevoEtiqueta,
        String titulo,
        String mensaje,
        boolean leida,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaLectura
) {
}
