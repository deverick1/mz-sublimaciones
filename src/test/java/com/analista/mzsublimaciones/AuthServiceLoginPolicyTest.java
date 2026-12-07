package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.AuthResponse;
import com.analista.mzsublimaciones.Dto.LoginRequest;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.AuthService;
import com.analista.mzsublimaciones.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceLoginPolicyTest {

    private static final ZoneId BUENOS_AIRES = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Instant NOW_INSTANT = Instant.parse("2026-12-07T15:00:00Z");

    private UsuarioRepository usuarioRepository;
    private ClienteRepository clienteRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthenticationManager authenticationManager;
    private Clock fixedClock;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        clienteRepository = mock(ClienteRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        authenticationManager = mock(AuthenticationManager.class);
        fixedClock = Clock.fixed(NOW_INSTANT, BUENOS_AIRES);
        authService = new AuthService(
                usuarioRepository,
                clienteRepository,
                passwordEncoder,
                jwtService,
                authenticationManager,
                fixedClock
        );
    }

    @Test
    @DisplayName("Login fallido: incrementa intentos atómicamente con bloqueo de 15 minutos y responde 401")
    void shouldIncrementAttemptsAtomically_whenAuthenticationFails() {
        // ARRANGE
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        usuario.setId(10L);
        when(usuarioRepository.findByEmail("ana@mz.com")).thenReturn(Optional.of(usuario));
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad"));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(new LoginRequest("ana@mz.com", "incorrecta")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        verify(usuarioRepository).incrementarIntentosLogin(
                10L,
                5,
                LocalDateTime.now(fixedClock).plusMinutes(15)
        );
    }

    @Test
    @DisplayName("Bloqueo activo: rechaza con 429 Too Many Requests sin invocar AuthenticationManager")
    void shouldReturnTooManyRequests_whenUserIsTemporarilyLocked() {
        // ARRANGE
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        usuario.setId(10L);
        usuario.setIntentosLoginFallidos(5);
        usuario.setBloqueoLoginHasta(LocalDateTime.now(fixedClock).plusMinutes(10));
        when(usuarioRepository.findByEmail("ana@mz.com")).thenReturn(Optional.of(usuario));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(new LoginRequest("ana@mz.com", "secreto")));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        verifyNoInteractions(authenticationManager);
    }

    @Test
    @DisplayName("Clave temporal: expone debeCambiarClave=true si vigente y rechaza 401 si venció")
    void shouldExposeMustChangeFlagOrRejectExpiredTempPassword_whenLoggingIn() {
        // ARRANGE
        Usuario vigente = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        vigente.setId(10L);
        vigente.setDebeCambiarClave(true);
        vigente.setClaveTemporalVence(LocalDateTime.now(fixedClock).plusHours(2));

        Usuario vencido = new Usuario("Pepe", "pepe@mz.com", "hash", Rol.CLIENTE);
        vencido.setId(11L);
        vencido.setDebeCambiarClave(true);
        vencido.setClaveTemporalVence(LocalDateTime.now(fixedClock).minusMinutes(1));

        when(usuarioRepository.findByEmail("ana@mz.com")).thenReturn(Optional.of(vigente));
        when(usuarioRepository.findByEmail("pepe@mz.com")).thenReturn(Optional.of(vencido));
        when(jwtService.generarToken(vigente)).thenReturn("jwt-temp");

        // ACT
        AuthResponse vigenteRes = authService.login(new LoginRequest("ana@mz.com", "ana@mz.com"));
        ResponseStatusException vencidoEx = assertThrows(ResponseStatusException.class,
                () -> authService.login(new LoginRequest("pepe@mz.com", "pepe@mz.com")));

        // ASSERT
        assertTrue(vigenteRes.debeCambiarClave());
        assertEquals("jwt-temp", vigenteRes.token());
        assertEquals(HttpStatus.UNAUTHORIZED, vencidoEx.getStatusCode());
    }

    @Test
    @DisplayName("Rotación JWT post cambio de clave: emite nuevo token solo si debeCambiarClave es false")
    void shouldIssueRotatedJwtAfterTempPasswordChange_whenFlagIsCleared() {
        // ARRANGE
        Usuario actualizado = new Usuario("Ana", "ana@mz.com", "new-hash", Rol.CLIENTE);
        actualizado.setDebeCambiarClave(false);
        actualizado.setTokenVersion(2L);

        Usuario pendiente = new Usuario("Pend", "pend@mz.com", "temp-hash", Rol.CLIENTE);
        pendiente.setDebeCambiarClave(true);

        when(usuarioRepository.findByEmail("ana@mz.com")).thenReturn(Optional.of(actualizado));
        when(usuarioRepository.findByEmail("pend@mz.com")).thenReturn(Optional.of(pendiente));
        when(jwtService.generarToken(actualizado)).thenReturn("jwt-rotado");

        // ACT
        AuthResponse okRes = authService.emitirTokenTrasCambioClave("ana@mz.com");
        ResponseStatusException pendingEx = assertThrows(ResponseStatusException.class,
                () -> authService.emitirTokenTrasCambioClave("pend@mz.com"));

        // ASSERT
        assertEquals("jwt-rotado", okRes.token());
        assertFalse(okRes.debeCambiarClave());
        assertEquals(HttpStatus.FORBIDDEN, pendingEx.getStatusCode());
        verify(jwtService, never()).generarToken(pendiente);
    }
}
