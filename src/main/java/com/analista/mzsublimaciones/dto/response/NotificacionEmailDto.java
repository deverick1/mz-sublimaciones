package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;

import java.time.LocalDateTime;

public record NotificacionEmailDto(
        Long id,
        Integer pedidoId,
        String codigoPedido,
        String destinatario,
        TipoNotificacionEmail tipo,
        EstadoNotificacionEmail estado,
        int intentos,
        String ultimoError,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaEnvio
) {
}
