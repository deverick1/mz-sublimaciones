package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.model.PedidoEstadoCambiadoEvent;
import com.analista.mzsublimaciones.service.NotificacionClienteService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Listener síncrono dentro de la misma transacción del pedido: persiste la notificación
 * in-app al cliente dueño y hace rollback atómico si la transición de estado falla.
 */
@Component
public class PedidoEstadoCambiadoEventListener {

    private final NotificacionClienteService notificacionClienteService;

    public PedidoEstadoCambiadoEventListener(NotificacionClienteService notificacionClienteService) {
        this.notificacionClienteService = notificacionClienteService;
    }

    @EventListener
    public void onPedidoEstadoCambiado(PedidoEstadoCambiadoEvent event) {
        if (event == null || event.pedidoId() == null || event.estadoNuevo() == null) {
            return;
        }
        if (event.estadoAnterior() != null && event.estadoAnterior() == event.estadoNuevo()) {
            return;
        }
        notificacionClienteService.registrarCambioEstadoPedido(
                event.pedidoId(),
                event.estadoAnterior() != null ? event.estadoAnterior().name() : null,
                event.estadoNuevo().name()
        );
    }
}
