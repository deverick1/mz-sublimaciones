package com.analista.mzsublimaciones.Dto;

import java.util.Map;

public record ResumenOperativoTallerDto(
        Map<String, Long> pedidosPorEstado,
        long pedidosRequierenReposicion,
        long notificacionesError,
        long notificacionesPendientes
) {
}
