package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.Model.TipoNotificacionEmail;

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
