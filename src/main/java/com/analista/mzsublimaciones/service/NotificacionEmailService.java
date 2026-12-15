package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.NotificacionEmailDto;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.model.NotificacionEmail;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.repository.NotificacionEmailRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Servicio de notificaciones por correo electrónico ({@code RF12}) ejecutado de forma
 * asíncrona ({@code @Async}) y tolerante a fallos SMTP para no provocar rollback en
 * acreditación de pagos ni avances del taller.
 */
@Service
public class NotificacionEmailService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionEmailService.class);
    private static final int MAX_ERROR_LENGTH = 1000;
    private static final String DEFAULT_FROM = "no-reply@mzsublimaciones.com";

    private final NotificacionEmailRepository notificacionEmailRepository;
    private final PedidoRepository pedidoRepository;
    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String fromAddress;

    @Autowired
    public NotificacionEmailService(
            NotificacionEmailRepository notificacionEmailRepository,
            PedidoRepository pedidoRepository,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${app.mail.from:" + DEFAULT_FROM + "}") String fromAddress
    ) {
        this(
                notificacionEmailRepository,
                pedidoRepository,
                mailSenderProvider.getIfAvailable(),
                mailEnabled,
                fromAddress
        );
    }

    public NotificacionEmailService(
            NotificacionEmailRepository notificacionEmailRepository,
            PedidoRepository pedidoRepository,
            JavaMailSender mailSender,
            boolean mailEnabled,
            String fromAddress
    ) {
        this.notificacionEmailRepository = notificacionEmailRepository;
        this.pedidoRepository = pedidoRepository;
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress != null && !fromAddress.isBlank()
                ? fromAddress.trim()
                : DEFAULT_FROM;
    }

    @Async("notificationTaskExecutor")
    public void enviarNotificacionAsync(Integer pedidoId, TipoNotificacionEmail tipo) {
        if (pedidoId == null || tipo == null) {
            return;
        }
        try {
            Pedido pedido = pedidoRepository.findById(pedidoId).orElse(null);
            if (pedido == null) {
                log.warn("Se omitió notificación {} porque no se encontró el pedido {}", tipo, pedidoId);
                return;
            }
            String destinatario = resolverDestinatario(pedido);
            if (destinatario == null) {
                log.debug("Pedido {} sin correo válido; se omite notificación {}", pedidoId, tipo);
                return;
            }

            NotificacionEmail notificacion = new NotificacionEmail();
            notificacion.setPedido(pedido);
            notificacion.setDestinatario(destinatario);
            notificacion.setTipo(tipo);
            notificacion.setEstado(EstadoNotificacionEmail.PENDIENTE);
            notificacion.setIntentos(0);
            notificacion.setFechaCreacion(LocalDateTime.now());

            procesarEnvioPersistente(notificacion);
        } catch (Exception ex) {
            log.error("Error inesperado preparando notificación {} para pedido {}: {}",
                    tipo, pedidoId, ex.getMessage(), ex);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificacionEmailDto> listarNotificaciones(EstadoNotificacionEmail estado, Integer pedidoId) {
        List<NotificacionEmail> lista;
        if (estado != null && pedidoId != null) {
            lista = notificacionEmailRepository.findByEstadoAndPedidoIdOrderByFechaCreacionDesc(estado, pedidoId);
        } else if (estado != null) {
            lista = notificacionEmailRepository.findByEstadoOrderByFechaCreacionDesc(estado);
        } else if (pedidoId != null) {
            lista = notificacionEmailRepository.findByPedidoIdOrderByFechaCreacionDesc(pedidoId);
        } else {
            lista = notificacionEmailRepository.findAllByOrderByFechaCreacionDesc();
        }
        return lista.stream().map(this::toDto).toList();
    }

    @Transactional
    public NotificacionEmailDto reintentarNotificacion(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificación no encontrada");
        }
        NotificacionEmail notificacion = notificacionEmailRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificación no encontrada"));
        if (notificacion.getEstado() == EstadoNotificacionEmail.ENVIADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La notificación ya fue enviada");
        }
        NotificacionEmail actualizada = procesarEnvioPersistente(notificacion);
        return toDto(actualizada);
    }

    private NotificacionEmail procesarEnvioPersistente(NotificacionEmail notificacion) {
        if (!mailEnabled || mailSender == null) {
            notificacion.setEstado(EstadoNotificacionEmail.PENDIENTE);
            notificacion.setUltimoError("Envío SMTP deshabilitado en el perfil activo");
            notificacion.setFechaEnvio(null);
            return notificacionEmailRepository.save(notificacion);
        }

        notificacion.setIntentos(notificacion.getIntentos() + 1);
        try {
            SimpleMailMessage message = construirMensaje(notificacion);
            mailSender.send(message);
            notificacion.setEstado(EstadoNotificacionEmail.ENVIADO);
            notificacion.setUltimoError(null);
            notificacion.setFechaEnvio(LocalDateTime.now());
        } catch (Exception ex) {
            log.warn("Fallo SMTP enviando {} para pedido {}: {}",
                    notificacion.getTipo(),
                    notificacion.getPedido() != null ? notificacion.getPedido().getId() : null,
                    ex.getMessage());
            notificacion.setEstado(EstadoNotificacionEmail.ERROR);
            notificacion.setUltimoError(truncarError(ex.getMessage(), ex));
            notificacion.setFechaEnvio(null);
        }
        return notificacionEmailRepository.save(notificacion);
    }

    private SimpleMailMessage construirMensaje(NotificacionEmail notificacion) {
        Pedido pedido = notificacion.getPedido();
        String referencia = resolverReferenciaPedido(pedido);
        String clienteNombre = resolverNombreCliente(pedido);

        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(fromAddress);
        msg.setTo(notificacion.getDestinatario());

        if (notificacion.getTipo() == TipoNotificacionEmail.PAGO_CONFIRMADO) {
            msg.setSubject("MZ Sublimaciones - Pago confirmado para tu pedido " + referencia);
            msg.setText("Hola " + clienteNombre + ",\n\n"
                    + "Confirmamos la acreditación de tu pago para el pedido " + referencia + ".\n"
                    + "Monto abonado: $" + PedidoAcreditacionSupport.resolverMontoPagado(pedido) + "\n"
                    + "Saldo pendiente: $" + PedidoAcreditacionSupport.resolverSaldoPendiente(pedido) + "\n\n"
                    + "Gracias por elegir MZ Sublimaciones.");
        } else {
            msg.setSubject("MZ Sublimaciones - ¡Tu pedido " + referencia + " está terminado!");
            msg.setText("Hola " + clienteNombre + ",\n\n"
                    + "Tu pedido " + referencia + " finalizó su producción en taller y está listo.\n"
                    + "Saldo pendiente: $" + PedidoAcreditacionSupport.resolverSaldoPendiente(pedido) + "\n\n"
                    + "Gracias por elegir MZ Sublimaciones.");
        }
        return msg;
    }

    private String resolverDestinatario(Pedido pedido) {
        if (esEmailValido(pedido.getEmailContacto())) {
            return pedido.getEmailContacto().trim();
        }
        Cliente cliente = pedido.getCliente();
        if (cliente != null && esEmailValido(cliente.getEmail())) {
            return cliente.getEmail().trim();
        }
        return null;
    }

    private boolean esEmailValido(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        return !trimmed.isEmpty() && trimmed.contains("@");
    }

    private String resolverReferenciaPedido(Pedido pedido) {
        if (pedido.getCodigo() != null && !pedido.getCodigo().isBlank()) {
            return pedido.getCodigo();
        }
        return "#" + pedido.getId();
    }

    private String resolverNombreCliente(Pedido pedido) {
        Cliente cliente = pedido.getCliente();
        if (cliente == null || cliente.getNombre() == null || cliente.getNombre().isBlank()) {
            return "cliente";
        }
        return cliente.getNombre().trim();
    }

    private String truncarError(String mensaje, Exception ex) {
        String texto = (mensaje != null && !mensaje.isBlank()) ? mensaje.trim() : ex.getClass().getSimpleName();
        return texto.length() > MAX_ERROR_LENGTH ? texto.substring(0, MAX_ERROR_LENGTH) : texto;
    }

    private NotificacionEmailDto toDto(NotificacionEmail entity) {
        Pedido pedido = entity.getPedido();
        return new NotificacionEmailDto(
                entity.getId(),
                pedido != null ? pedido.getId() : null,
                pedido != null ? pedido.getCodigo() : null,
                entity.getDestinatario(),
                entity.getTipo(),
                entity.getEstado(),
                entity.getIntentos(),
                entity.getUltimoError(),
                entity.getFechaCreacion(),
                entity.getFechaEnvio()
        );
    }
}
