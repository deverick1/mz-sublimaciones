package com.analista.mzsublimaciones.dto.response;

import java.util.Map;

public record ResumenOperativoTallerDto(
        Map<String, Long> pedidosPorEstado,
        long pedidosRequierenReposicion,
        long notificacionesError,
        long notificacionesPendientes
) {
}
