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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificacionClienteServiceImplTest {

    @Mock
    private NotificacionClienteRepository notificacionRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private NotificacionClienteServiceImpl service;
    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-12T03:00:00Z"), ZoneOffset.UTC);
        service = new NotificacionClienteServiceImpl(
                notificacionRepository,
                pedidoRepository,
                usuarioRepository,
                new NotificacionClienteMapper(),
                fixedClock
        );
    }

    @Test
    @DisplayName("Cambio real de estado: crea notificación con número de pedido y nuevo estado para el cliente dueño")
    void shouldCreateNotificationWithOrderNumberAndNewStatus_whenRealStatusTransitionOccurs() {
        // ARRANGE
        Usuario dueno = crearUsuario(10L, "dueno@mz.com", Rol.CLIENTE);
        Pedido pedido = crearPedidoConDueno(99, "MZ-2026-0099", dueno);

        when(pedidoRepository.findById(99)).thenReturn(Optional.of(pedido));
        when(notificacionRepository.findTop1ByUsuarioIdAndPedidoIdOrderByFechaCreacionDescIdDesc(10L, 99))
                .thenReturn(Optional.empty());

        // ACT
        service.registrarCambioEstadoPedido(99, EstadoPedidoV3.CONFIRMADO.name(), EstadoPedidoV3.EN_PRODUCCION.name());

        // ASSERT
        ArgumentCaptor<NotificacionCliente> captor = ArgumentCaptor.forClass(NotificacionCliente.class);
        verify(notificacionRepository).save(captor.capture());
        NotificacionCliente guardada = captor.getValue();
        assertEquals(dueno, guardada.getUsuario());
        assertEquals(pedido, guardada.getPedido());
        assertEquals("#MZ-2026-0099", guardada.getNumeroPedido());
        assertEquals(EstadoPedidoV3.CONFIRMADO, guardada.getEstadoAnterior());
        assertEquals(EstadoPedidoV3.EN_PRODUCCION, guardada.getEstadoNuevo());
        assertTrue(guardada.getMensaje().contains("#MZ-2026-0099"));
        assertTrue(guardada.getMensaje().contains("En producción"));
        assertFalse(guardada.isLeida());
        assertEquals(LocalDateTime.of(2026, 12, 12, 3, 0), guardada.getFechaCreacion());
    }

    @Test
    @DisplayName("Sin duplicados: no dispara notificación si el estado anterior y el nuevo son iguales")
    void shouldNotCreateNotification_whenSavingSameStatus() {
        // ARRANGE / ACT
        service.registrarCambioEstadoPedido(99, EstadoPedidoV3.EN_PRODUCCION.name(), EstadoPedidoV3.EN_PRODUCCION.name());

        // ASSERT
        verify(pedidoRepository, never()).findById(any());
        verify(notificacionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Sin duplicados: omite creación si la última notificación guardada del pedido ya tiene el mismo estado nuevo")
    void shouldNotCreateDuplicateNotification_whenLatestStoredNotificationHasSameNewStatus() {
        // ARRANGE
        Usuario dueno = crearUsuario(10L, "dueno@mz.com", Rol.CLIENTE);
        Pedido pedido = crearPedidoConDueno(99, "MZ-2026-0099", dueno);
        NotificacionCliente previa = new NotificacionCliente();
        previa.setId(5L);
        previa.setEstadoNuevo(EstadoPedidoV3.TERMINADO);

        when(pedidoRepository.findById(99)).thenReturn(Optional.of(pedido));
        when(notificacionRepository.findTop1ByUsuarioIdAndPedidoIdOrderByFechaCreacionDescIdDesc(10L, 99))
                .thenReturn(Optional.of(previa));

        // ACT
        service.registrarCambioEstadoPedido(99, null, EstadoPedidoV3.TERMINADO.name());

        // ASSERT
        verify(notificacionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Seguridad por propietario: lanza ResourceNotFoundException si otro usuario intenta marcar como leída una notificación ajena")
    void shouldThrowResourceNotFoundException_whenAnotherUserAttemptsToMarkNotificationAsRead() {
        // ARRANGE
        Usuario otroCliente = crearUsuario(20L, "otro@mz.com", Rol.CLIENTE);
        when(usuarioRepository.findByEmail("otro@mz.com")).thenReturn(Optional.of(otroCliente));
        when(notificacionRepository.findByIdAndUsuarioId(77L, 20L)).thenReturn(Optional.empty());

        // ACT & ASSERT
        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> service.marcarComoLeida(77L, "otro@mz.com")
        );
        assertEquals("Notificación no encontrada", ex.getMessage());
        verify(notificacionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Lectura individual: marca la notificación como leída con fecha de lectura cuando pertenece al dueño")
    void shouldMarkNotificationAsRead_whenOwnerRequestsIt() {
        // ARRANGE
        Usuario dueno = crearUsuario(10L, "dueno@mz.com", Rol.CLIENTE);
        Pedido pedido = crearPedidoConDueno(99, "MZ-2026-0099", dueno);
        NotificacionCliente notif = new NotificacionCliente();
        notif.setId(77L);
        notif.setUsuario(dueno);
        notif.setPedido(pedido);
        notif.setNumeroPedido("#MZ-2026-0099");
        notif.setEstadoNuevo(EstadoPedidoV3.TERMINADO);
        notif.setTitulo("Pedido #MZ-2026-0099 — Listo para retirar / entregar");
        notif.setMensaje("Tu pedido #MZ-2026-0099 está listo.");
        notif.setLeida(false);
        notif.setFechaCreacion(LocalDateTime.of(2026, 12, 12, 2, 0));

        when(usuarioRepository.findByEmail("dueno@mz.com")).thenReturn(Optional.of(dueno));
        when(notificacionRepository.findByIdAndUsuarioId(77L, 10L)).thenReturn(Optional.of(notif));
        when(notificacionRepository.save(any(NotificacionCliente.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        NotificacionClienteResponseDTO result = service.marcarComoLeida(77L, "dueno@mz.com");

        // ASSERT
        assertTrue(result.leida());
        assertNotNull(result.fechaLectura());
        assertEquals("#MZ-2026-0099", result.numeroPedido());
        assertEquals("TERMINADO", result.estadoNuevo());
        assertEquals("Listo para retirar / entregar", result.estadoNuevoEtiqueta());
    }

    @Test
    @DisplayName("Resumen y lectura masiva: devuelve solo notificaciones del cliente autenticado y permite marcar todas como leídas")
    void shouldReturnOwnerSummaryAndMarkAllAsRead_whenRequestedByOwner() {
        // ARRANGE
        Usuario dueno = crearUsuario(10L, "dueno@mz.com", Rol.CLIENTE);
        when(usuarioRepository.findByEmail("dueno@mz.com")).thenReturn(Optional.of(dueno));
        when(notificacionRepository.countByUsuarioIdAndLeidaFalse(10L)).thenReturn(2L);
        when(notificacionRepository.findTop20ByUsuarioIdOrderByFechaCreacionDescIdDesc(10L)).thenReturn(List.of());
        when(notificacionRepository.marcarTodasComoLeidas(eq(10L), any(LocalDateTime.class))).thenReturn(2);

        // ACT
        NotificacionClienteResumenResponseDTO resumen = service.obtenerResumenParaCliente("dueno@mz.com");
        NotificacionClienteLecturaMasivaResponseDTO masiva = service.marcarTodasComoLeidas("dueno@mz.com");

        // ASSERT
        assertEquals(2L, resumen.noLeidas());
        assertEquals(2, masiva.actualizadas());
        assertEquals(0L, masiva.noLeidas());
    }

    private Usuario crearUsuario(Long id, String email, Rol rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail(email);
        u.setNombre("Usuario " + id);
        u.setRol(rol);
        u.setActivo(true);
        return u;
    }

    private Pedido crearPedidoConDueno(int id, String codigo, Usuario dueno) {
        Cliente cliente = new Cliente();
        cliente.setId(500 + id);
        cliente.setNombre("Cliente");
        cliente.setEmail(dueno.getEmail());
        cliente.setUsuario(dueno);

        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setCodigo(codigo);
        pedido.setCliente(cliente);
        return pedido;
    }
}
