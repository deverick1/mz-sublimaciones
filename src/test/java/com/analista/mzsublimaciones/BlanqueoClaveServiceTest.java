package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.BlanqueoClaveAuditoria;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.BlanqueoClaveAuditoriaRepository;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.BlanqueoClaveService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BlanqueoClaveServiceTest {

    private static final ZoneId BUENOS_AIRES = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Instant NOW_INSTANT = Instant.parse("2026-12-07T15:00:00Z");

    private ClienteRepository clienteRepository;
    private UsuarioRepository usuarioRepository;
    private BlanqueoClaveAuditoriaRepository auditoriaRepository;
    private PasswordEncoder passwordEncoder;
    private Clock fixedClock;
    private BlanqueoClaveService service;

    @BeforeEach
    void setUp() {
        clienteRepository = mock(ClienteRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        auditoriaRepository = mock(BlanqueoClaveAuditoriaRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        fixedClock = Clock.fixed(NOW_INSTANT, BUENOS_AIRES);
        service = new BlanqueoClaveService(
                clienteRepository,
                usuarioRepository,
                auditoriaRepository,
                passwordEncoder,
                fixedClock
        );
    }

    @Test
    @DisplayName("Blanqueo ADMIN: asigna email normalizado, vence en 24h, invalida tokens y audita")
    void shouldResetClientPasswordAndAudit_whenAdminRequestsResetForValidClient() {
        // ARRANGE
        Usuario admin = new Usuario("Admin", "admin@mz.com", "hash-admin", Rol.ADMIN);
        admin.setId(1L);

        Usuario clienteUser = new Usuario("Ana", "ana.cliente@mz.com", "old-hash", Rol.CLIENTE);
        clienteUser.setId(22L);
        clienteUser.setTokenVersion(2L);
        clienteUser.setIntentosLoginFallidos(4);
        clienteUser.setBloqueoLoginHasta(LocalDateTime.now(fixedClock).plusMinutes(10));

        Cliente cliente = new Cliente();
        cliente.setId(5);
        cliente.setUsuario(clienteUser);
        cliente.setEmail("ana.cliente@mz.com");

        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(clienteRepository.findById(5)).thenReturn(Optional.of(cliente));
        when(passwordEncoder.encode("ana.cliente@mz.com")).thenReturn("$2a$tempHash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        when(auditoriaRepository.save(any(BlanqueoClaveAuditoria.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        service.blanquearClave(5, "admin@mz.com");

        // ASSERT
        assertEquals("$2a$tempHash", clienteUser.getPassword());
        assertTrue(clienteUser.isDebeCambiarClave());
        assertEquals(LocalDateTime.now(fixedClock).plusHours(24), clienteUser.getClaveTemporalVence());
        assertEquals(3L, clienteUser.getTokenVersion());
        assertEquals(0, clienteUser.getIntentosLoginFallidos());
        assertNull(clienteUser.getBloqueoLoginHasta());

        ArgumentCaptor<BlanqueoClaveAuditoria> auditCaptor = ArgumentCaptor.forClass(BlanqueoClaveAuditoria.class);
        verify(auditoriaRepository).save(auditCaptor.capture());
        assertEquals(admin, auditCaptor.getValue().getAdmin());
        assertEquals(clienteUser, auditCaptor.getValue().getCliente());
        assertEquals(LocalDateTime.now(fixedClock), auditCaptor.getValue().getFecha());
    }

    @Test
    @DisplayName("Blanqueo: rechaza usuarios no ADMIN, clientes inexistentes, sin cuenta o cuentas no CLIENTE")
    void shouldRejectReset_whenCallerNotAdminOrTargetInvalid() {
        // ARRANGE
        Usuario empleado = new Usuario("Emp", "emp@mz.com", "h", Rol.EMPLEADO);
        Usuario admin = new Usuario("Admin", "admin@mz.com", "h", Rol.ADMIN);
        Cliente sinUsuario = new Cliente();
        sinUsuario.setId(9);
        Usuario targetAdminUser = new Usuario("OtroAdmin", "otro@mz.com", "h", Rol.ADMIN);
        Cliente conCuentaAdmin = new Cliente();
        conCuentaAdmin.setId(10);
        conCuentaAdmin.setUsuario(targetAdminUser);

        when(usuarioRepository.findByEmail("emp@mz.com")).thenReturn(Optional.of(empleado));
        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(clienteRepository.findById(99)).thenReturn(Optional.empty());
        when(clienteRepository.findById(9)).thenReturn(Optional.of(sinUsuario));
        when(clienteRepository.findById(10)).thenReturn(Optional.of(conCuentaAdmin));

        // ACT & ASSERT
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> service.blanquearClave(5, "emp@mz.com")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> service.blanquearClave(99, "admin@mz.com")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ResponseStatusException.class, () -> service.blanquearClave(9, "admin@mz.com")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> service.blanquearClave(10, "admin@mz.com")).getStatusCode());
        verify(auditoriaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cambio de clave temporal: actualiza hash, limpia temporalidad y rota tokenVersion")
    void shouldUpdatePasswordAndClearTemporaryState_whenClientProvidesValidNewPassword() {
        // ARRANGE
        Usuario cliente = new Usuario("Ana", "ana@mz.com", "$2a$tempHash", Rol.CLIENTE);
        cliente.setId(22L);
        cliente.setDebeCambiarClave(true);
        cliente.setClaveTemporalVence(LocalDateTime.now(fixedClock).plusHours(2));
        cliente.setTokenVersion(3L);
        cliente.setIntentosLoginFallidos(1);

        when(usuarioRepository.findByEmail("ana@mz.com")).thenReturn(Optional.of(cliente));
        when(passwordEncoder.matches("NuevaClaveSegura1", "$2a$tempHash")).thenReturn(false);
        when(passwordEncoder.encode("NuevaClaveSegura1")).thenReturn("$2a$newHash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        service.cambiarClaveTemporal("ana@mz.com", "NuevaClaveSegura1", "NuevaClaveSegura1");

        // ASSERT
        assertEquals("$2a$newHash", cliente.getPassword());
        assertFalse(cliente.isDebeCambiarClave());
        assertNull(cliente.getClaveTemporalVence());
        assertEquals(4L, cliente.getTokenVersion());
        assertEquals(0, cliente.getIntentosLoginFallidos());
        assertNull(cliente.getBloqueoLoginHasta());
    }

    @Test
    @DisplayName("Cambio de clave temporal: rechaza clave vencida, corta, distinta confirmación o igual al correo/anterior")
    void shouldRejectTemporaryPasswordChange_whenExpiredOrInvalidNewPassword() {
        // ARRANGE
        Usuario vencido = new Usuario("Venc", "venc@mz.com", "$2a$temp", Rol.CLIENTE);
        vencido.setDebeCambiarClave(true);
        vencido.setClaveTemporalVence(LocalDateTime.now(fixedClock).minusMinutes(1));

        Usuario vigente = new Usuario("Vig", "vig@mz.com", "$2a$temp", Rol.CLIENTE);
        vigente.setDebeCambiarClave(true);
        vigente.setClaveTemporalVence(LocalDateTime.now(fixedClock).plusHours(5));

        when(usuarioRepository.findByEmail("venc@mz.com")).thenReturn(Optional.of(vencido));
        when(usuarioRepository.findByEmail("vig@mz.com")).thenReturn(Optional.of(vigente));
        when(passwordEncoder.matches("ClaveAnterior1", "$2a$temp")).thenReturn(true);

        // ACT & ASSERT
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class,
                        () -> service.cambiarClaveTemporal("venc@mz.com", "NuevaClave123", "NuevaClave123")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.cambiarClaveTemporal("vig@mz.com", "corta", "corta")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.cambiarClaveTemporal("vig@mz.com", "ClaveValida1", "OtraClave2")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.cambiarClaveTemporal("vig@mz.com", "vig@mz.com", "vig@mz.com")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.cambiarClaveTemporal("vig@mz.com", "ClaveAnterior1", "ClaveAnterior1")).getStatusCode());
    }
}
