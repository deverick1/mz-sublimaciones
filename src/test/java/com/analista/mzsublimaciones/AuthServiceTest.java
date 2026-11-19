package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.AuthResponse;
import com.analista.mzsublimaciones.Dto.RegistroRequest;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.AuthService;
import com.analista.mzsublimaciones.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link AuthService} following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-05 and RN-01 / RN-02 of [M01].
 */
class AuthServiceTest {

    private UsuarioRepository usuarioRepository;
    private ClienteRepository clienteRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthenticationManager authenticationManager;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        clienteRepository = mock(ClienteRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        authenticationManager = mock(AuthenticationManager.class);
        authService = new AuthService(
                usuarioRepository,
                clienteRepository,
                passwordEncoder,
                jwtService,
                authenticationManager
        );
    }

    @Test
    @DisplayName("CA-05: Registro válido crea Usuario CLIENTE con teléfono y Cliente vinculado por usuario_id")
    void shouldCreateUsuarioAndLinkedCliente_whenRegistrationIsValid() {
        // ARRANGE
        RegistroRequest request = new RegistroRequest(
                "  Lucía ",
                " Gómez ",
                "  NUEVO@Cliente.com ",
                "1155667788",
                "secreto123"
        );
        when(usuarioRepository.existsByEmail("nuevo@cliente.com")).thenReturn(false);
        when(passwordEncoder.encode("secreto123")).thenReturn("$2a$10$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            u.setId(10L);
            return u;
        });
        when(clienteRepository.findByEmailIgnoreCase("nuevo@cliente.com")).thenReturn(Optional.empty());
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generarToken(any(Usuario.class))).thenReturn("jwt-token");

        // ACT
        AuthResponse response = authService.registrar(request);

        // ASSERT
        assertNotNull(response);
        assertEquals("jwt-token", response.token());
        assertEquals("Lucía", response.nombre());
        assertEquals("CLIENTE", response.rol());

        ArgumentCaptor<Usuario> usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuarioCaptor.capture());
        Usuario savedUsuario = usuarioCaptor.getValue();
        assertEquals("nuevo@cliente.com", savedUsuario.getEmail());
        assertEquals("1155667788", savedUsuario.getTelefono());
        assertEquals(Rol.CLIENTE, savedUsuario.getRol());
        assertTrue(savedUsuario.isActivo());

        ArgumentCaptor<Cliente> clienteCaptor = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(clienteCaptor.capture());
        Cliente savedCliente = clienteCaptor.getValue();
        assertEquals("Lucía", savedCliente.getNombre());
        assertEquals("Gómez", savedCliente.getApellido());
        assertEquals("1155667788", savedCliente.getTelefono());
        assertNotNull(savedCliente.getUsuario());
        assertEquals(10L, savedCliente.getUsuario().getId());
    }

    @Test
    @DisplayName("CA-05 / RN-02: Reconcilia cliente mostrador existente con el mismo email sin duplicar")
    void shouldLinkExistingWalkInCliente_whenEmailMatchesWithoutUsuario() {
        // ARRANGE
        RegistroRequest request = new RegistroRequest(
                "Carlos",
                "Pérez",
                "mostrador@mz.com",
                "1144332211",
                "secreto123"
        );
        Cliente existingWalkIn = new Cliente();
        existingWalkIn.setId(77);
        existingWalkIn.setEmail("mostrador@mz.com");
        existingWalkIn.setUsuario(null);

        when(usuarioRepository.existsByEmail("mostrador@mz.com")).thenReturn(false);
        when(passwordEncoder.encode("secreto123")).thenReturn("$2a$10$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            u.setId(25L);
            return u;
        });
        when(clienteRepository.findByEmailIgnoreCase("mostrador@mz.com")).thenReturn(Optional.of(existingWalkIn));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generarToken(any(Usuario.class))).thenReturn("jwt-walkin");

        // ACT
        AuthResponse response = authService.registrar(request);

        // ASSERT
        assertEquals("jwt-walkin", response.token());
        ArgumentCaptor<Cliente> clienteCaptor = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(clienteCaptor.capture());
        Cliente updatedCliente = clienteCaptor.getValue();
        assertEquals(77, updatedCliente.getId());
        assertNotNull(updatedCliente.getUsuario());
        assertEquals(25L, updatedCliente.getUsuario().getId());
    }

    @Test
    @DisplayName("CA-05 / RN-01: Rechaza registro con 409 CONFLICT cuando el email ya existe")
    void shouldRejectRegistrationWithConflict_whenEmailAlreadyExists() {
        // ARRANGE
        RegistroRequest request = new RegistroRequest(
                "Ana",
                "Ruiz",
                "REPETIDO@mz.com",
                "1199887766",
                "secreto123"
        );
        when(usuarioRepository.existsByEmail("repetido@mz.com")).thenReturn(true);

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.registrar(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("El email ya está registrado", ex.getReason());
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verifyNoInteractions(clienteRepository);
    }

    @ParameterizedTest(name = "CA-05: Rechaza registro inválido esperando 400 ({3})")
    @CsvSource({
            "'', valido@mz.com, 123456, El nombre es obligatorio",
            "Juan, correo-invalido, 123456, Ingresá un email válido",
            "Juan, valido@mz.com, 12345, La contraseña debe tener al menos 6 caracteres"
    })
    @DisplayName("CA-05: Valida campos obligatorios y formato de entrada en el registro")
    void shouldRejectRegistrationWithBadRequest_whenInputIsInvalid(
            String nombre,
            String email,
            String password,
            String expectedMessage
    ) {
        // ARRANGE
        RegistroRequest request = new RegistroRequest(nombre, "Apellido", email, "1122334455", password);

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.registrar(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(usuarioRepository);
    }
}
