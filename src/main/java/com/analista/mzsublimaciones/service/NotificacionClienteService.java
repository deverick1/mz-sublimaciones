package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.NotificacionClienteLecturaMasivaResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResumenResponseDTO;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;

public interface NotificacionClienteService {

    void registrarCambioEstadoPedido(Integer pedidoId, EstadoPedidoV3 estadoAnterior, EstadoPedidoV3 estadoNuevo);

    NotificacionClienteResumenResponseDTO obtenerResumenParaCliente(String usuarioEmail);

    NotificacionClienteResponseDTO marcarComoLeida(Long notificacionId, String usuarioEmail);

    NotificacionClienteLecturaMasivaResponseDTO marcarTodasComoLeidas(String usuarioEmail);
}
