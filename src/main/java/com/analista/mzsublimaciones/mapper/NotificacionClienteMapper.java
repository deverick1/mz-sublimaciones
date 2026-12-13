package com.analista.mzsublimaciones.mapper;

import com.analista.mzsublimaciones.dto.response.NotificacionClienteResponseDTO;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.NotificacionCliente;
import org.springframework.stereotype.Component;

@Component
public class NotificacionClienteMapper {

    public NotificacionClienteResponseDTO toResponseDTO(NotificacionCliente entity) {
        if (entity == null) {
            return null;
        }
        Integer pedidoId = entity.getPedido() != null ? entity.getPedido().getId() : null;
        String estadoAnterior = entity.getEstadoAnterior() != null ? entity.getEstadoAnterior().name() : null;
        String estadoNuevo = entity.getEstadoNuevo() != null ? entity.getEstadoNuevo().name() : null;
        return new NotificacionClienteResponseDTO(
                entity.getId(),
                pedidoId,
                entity.getNumeroPedido(),
                estadoAnterior,
                estadoNuevo,
                etiquetarEstado(entity.getEstadoNuevo()),
                entity.getTitulo(),
                entity.getMensaje(),
                entity.isLeida(),
                entity.getFechaCreacion(),
                entity.getFechaLectura()
        );
    }

    public String etiquetarEstado(EstadoPedidoV3 estado) {
        if (estado == null) {
            return "Actualizado";
        }
        return switch (estado) {
            case PENDIENTE_PAGO -> "Pendiente de pago";
            case PENDIENTE_SENA -> "Pendiente de seña";
            case SENADO -> "Señado";
            case CONFIRMADO -> "Confirmado";
            case EN_PRODUCCION -> "En producción";
            case TERMINADO -> "Listo para retirar / entregar";
            case ENTREGADO -> "Entregado";
            case PAGADO_DISPONIBLE -> "Disponible para descarga";
            case CANCELADO -> "Cancelado";
        };
    }
}
