package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.PedidoNotificacionEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Listener post-commit que dispara el envío asíncrono de correo solo cuando la
 * transacción de pago o taller fue confirmada exitosamente.
 */
@Component
public class PedidoNotificacionEventListener {

    private final NotificacionEmailService notificacionEmailService;

    public PedidoNotificacionEventListener(NotificacionEmailService notificacionEmailService) {
        this.notificacionEmailService = notificacionEmailService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPedidoNotificacionEvent(PedidoNotificacionEvent event) {
        if (event != null && event.pedidoId() != null && event.tipo() != null) {
            notificacionEmailService.enviarNotificacionAsync(event.pedidoId(), event.tipo());
        }
    }
}
