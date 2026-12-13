package com.analista.mzsublimaciones.dto.response;

import java.util.List;

public record NotificacionClienteResumenResponseDTO(
        long noLeidas,
        List<NotificacionClienteResponseDTO> notificaciones
) {
}
