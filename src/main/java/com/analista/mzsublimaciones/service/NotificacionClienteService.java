package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.NotificacionClienteLecturaMasivaResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResumenResponseDTO;

public interface NotificacionClienteService {

    void registrarCambioEstadoPedido(Integer pedidoId, String estadoAnterior, String estadoNuevo);

    NotificacionClienteResumenResponseDTO obtenerResumenParaCliente(String usuarioEmail);

    NotificacionClienteResponseDTO marcarComoLeida(Long notificacionId, String usuarioEmail);

    NotificacionClienteLecturaMasivaResponseDTO marcarTodasComoLeidas(String usuarioEmail);
}
