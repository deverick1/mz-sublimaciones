package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.dto.response.NotificacionClienteLecturaMasivaResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResponseDTO;
import com.analista.mzsublimaciones.dto.response.NotificacionClienteResumenResponseDTO;
import com.analista.mzsublimaciones.exception.ResourceNotFoundException;
import com.analista.mzsublimaciones.mapper.NotificacionClienteMapper;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.NotificacionCliente;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.NotificacionClienteRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import com.analista.mzsublimaciones.service.NotificacionClienteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class NotificacionClienteServiceImpl implements NotificacionClienteService {

    private final NotificacionClienteRepository notificacionRepository;
    private final PedidoRepository pedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacionClienteMapper mapper;
    private final Clock clock;

    public NotificacionClienteServiceImpl(
            NotificacionClienteRepository notificacionRepository,
            PedidoRepository pedidoRepository,
            UsuarioRepository usuarioRepository,
            NotificacionClienteMapper mapper,
            Clock clock
    ) {
        this.notificacionRepository = notificacionRepository;
        this.pedidoRepository = pedidoRepository;
        this.usuarioRepository = usuarioRepository;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void registrarCambioEstadoPedido(
            Integer pedidoId,
            String estadoAnteriorRaw,
            String estadoNuevoRaw
    ) {
        EstadoPedidoV3 estadoAnterior = parseEstado(estadoAnteriorRaw);
        EstadoPedidoV3 estadoNuevo = parseEstado(estadoNuevoRaw);
        if (pedidoId == null || estadoNuevo == null) {
            return;
        }
        if (estadoAnterior != null && estadoAnterior == estadoNuevo) {
            return;
        }

        Pedido pedido = pedidoRepository.findById(pedidoId).orElse(null);
        if (pedido == null) {
            return;
        }

        Usuario destinatario = resolverUsuarioDuenoPedido(pedido).orElse(null);
        if (destinatario == null || !destinatario.isActivo()) {
            return;
        }

        // Defensa adicional contra duplicados si la última notificación de este pedido ya registra el mismo estado
        Optional<NotificacionCliente> ultima = notificacionRepository
                .findTop1ByUsuarioIdAndPedidoIdOrderByFechaCreacionDescIdDesc(destinatario.getId(), pedido.getId());
        if (ultima.isPresent() && ultima.get().getEstadoNuevo() == estadoNuevo) {
            return;
        }

        String numeroPedido = resolverNumeroPedido(pedido);
        String etiquetaEstado = mapper.etiquetarEstado(estadoNuevo);

        NotificacionCliente notificacion = new NotificacionCliente();
        notificacion.setUsuario(destinatario);
        notificacion.setPedido(pedido);
        notificacion.setNumeroPedido(numeroPedido);
        notificacion.setEstadoAnterior(estadoAnterior);
        notificacion.setEstadoNuevo(estadoNuevo);
        notificacion.setTitulo("Pedido " + numeroPedido + " — " + etiquetaEstado);
        notificacion.setMensaje(construirMensaje(numeroPedido, estadoNuevo, etiquetaEstado));
        notificacion.setLeida(false);
        notificacion.setFechaCreacion(LocalDateTime.now(clock));

        notificacionRepository.save(notificacion);
    }

    @Override
    public NotificacionClienteResumenResponseDTO obtenerResumenParaCliente(String usuarioEmail) {
        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        long noLeidas = notificacionRepository.countByUsuarioIdAndLeidaFalse(usuario.getId());
        List<NotificacionClienteResponseDTO> items = notificacionRepository
                .findTop20ByUsuarioIdOrderByFechaCreacionDescIdDesc(usuario.getId())
                .stream()
                .map(mapper::toResponseDTO)
                .toList();
        return new NotificacionClienteResumenResponseDTO(noLeidas, items);
    }

    @Override
    @Transactional
    public NotificacionClienteResponseDTO marcarComoLeida(Long notificacionId, String usuarioEmail) {
        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        NotificacionCliente notificacion = notificacionRepository
                .findByIdAndUsuarioId(notificacionId, usuario.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada"));

        if (!notificacion.isLeida()) {
            notificacion.setLeida(true);
            notificacion.setFechaLectura(LocalDateTime.now(clock));
            notificacion = notificacionRepository.save(notificacion);
        }
        return mapper.toResponseDTO(notificacion);
    }

    @Override
    @Transactional
    public NotificacionClienteLecturaMasivaResponseDTO marcarTodasComoLeidas(String usuarioEmail) {
        Usuario usuario = resolverUsuarioAutenticado(usuarioEmail);
        int actualizadas = notificacionRepository.marcarTodasComoLeidas(usuario.getId(), LocalDateTime.now(clock));
        return new NotificacionClienteLecturaMasivaResponseDTO(actualizadas, 0L);
    }

    private Usuario resolverUsuarioAutenticado(String usuarioEmail) {
        if (usuarioEmail == null || usuarioEmail.isBlank()) {
            throw new ResourceNotFoundException("Usuario autenticado no encontrado");
        }
        return usuarioRepository.findByEmail(usuarioEmail.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));
    }

    private Optional<Usuario> resolverUsuarioDuenoPedido(Pedido pedido) {
        Cliente cliente = pedido.getCliente();
        if (cliente != null && cliente.getUsuario() != null) {
            return Optional.of(cliente.getUsuario());
        }
        if (cliente != null && cliente.getEmail() != null && !cliente.getEmail().isBlank()) {
            return usuarioRepository.findByEmail(cliente.getEmail().trim())
                    .filter(u -> u.getRol() == Rol.CLIENTE);
        }
        if (pedido.getEmailContacto() != null && !pedido.getEmailContacto().isBlank()) {
            return usuarioRepository.findByEmail(pedido.getEmailContacto().trim())
                    .filter(u -> u.getRol() == Rol.CLIENTE);
        }
        return Optional.empty();
    }

    private EstadoPedidoV3 parseEstado(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return EstadoPedidoV3.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String resolverNumeroPedido(Pedido pedido) {
        if (pedido.getCodigo() != null && !pedido.getCodigo().isBlank()) {
            String code = pedido.getCodigo().trim();
            return code.startsWith("#") ? code : "#" + code;
        }
        return "#" + pedido.getId();
    }

    private String construirMensaje(String numeroPedido, EstadoPedidoV3 estadoNuevo, String etiquetaEstado) {
        return switch (estadoNuevo) {
            case CONFIRMADO -> "Tu pedido " + numeroPedido + " fue confirmado y está listo para pasar a producción.";
            case EN_PRODUCCION -> "Tu pedido " + numeroPedido + " pasó a En producción en nuestro taller.";
            case TERMINADO -> "¡Buenas noticias! Tu pedido " + numeroPedido + " está terminado y listo para retirar o entregar.";
            case ENTREGADO -> "Tu pedido " + numeroPedido + " fue marcado como Entregado. ¡Gracias por tu compra!";
            case PAGADO_DISPONIBLE -> "Tu pedido " + numeroPedido + " ya está disponible para descargar desde tu perfil.";
            case SENADO -> "Registramos la seña de tu pedido " + numeroPedido + ".";
            case CANCELADO -> "Tu pedido " + numeroPedido + " pasó al estado Cancelado.";
            default -> "Tu pedido " + numeroPedido + " cambió al estado: " + etiquetaEstado + ".";
        };
    }
}
