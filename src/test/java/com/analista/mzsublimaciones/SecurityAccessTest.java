package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Security.JwtAuthFilter;
import com.analista.mzsublimaciones.Service.JwtService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration security test suite for 3-role RBAC and dual JWT (Bearer + HttpOnly Cookie) authentication
 * following ATDD and AAA pattern. Covers CA-02 and CA-04 of [M01].
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @ParameterizedTest(name = "CA-02: Usuario anónimo recibe 401 en {0}")
    @ValueSource(strings = {
            "/api/pedidos",
            "/api/pagos",
            "/api/clientes",
            "/api/insumos",
            "/api/reportes/financiero",
            "/api/cliente/datos"
    })
    @DisplayName("CA-02: Rechaza con 401 Unauthorized a usuarios no autenticados en APIs protegidas")
    void shouldReturnUnauthorized_whenUnauthenticatedUserRequestsProtectedEndpoint(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "CA-02: Rol EMPLEADO recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/pedidos, 200",
            "/api/pagos, 200",
            "/api/clientes, 200",
            "/api/insumos, 403",
            "/api/reportes/financiero, 403"
    })
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("CA-02: Aplica matriz de autorización para el rol EMPLEADO (taller, mostrador y caja sin reportes)")
    void shouldEnforceEmpleadoAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "CA-02: Rol CLIENTE recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/pedidos, 403",
            "/api/pagos, 403",
            "/api/clientes, 403",
            "/api/insumos, 403",
            "/api/reportes/financiero, 403"
    })
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("CA-02: Bloquea con 403 Forbidden al rol CLIENTE en APIs administrativas")
    void shouldEnforceClienteAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "CA-02: Rol ADMIN accede con 200 OK a {0}")
    @ValueSource(strings = {
            "/api/pedidos",
            "/api/pagos",
            "/api/clientes",
            "/api/insumos",
            "/api/reportes/financiero"
    })
    @WithMockUser(roles = "ADMIN")
    @DisplayName("CA-02: Permite acceso total (200 OK) al rol ADMIN en todas las APIs")
    void shouldAllowAccess_whenAdminRequestsAdminEndpoint(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-04: Autentica peticiones mediante cookie HttpOnly MZ_AUTH_TOKEN sin header Authorization")
    void shouldAuthenticateRequest_whenValidJwtCookieIsProvidedWithoutHeader() throws Exception {
        // ARRANGE
        String email = "cookie-client-test@mzsublimaciones.com";
        Usuario clienteUsuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    Usuario u = new Usuario("Cliente Cookie", email, passwordEncoder.encode("Secret123"), Rol.CLIENTE);
                    u.setActivo(true);
                    return usuarioRepository.save(u);
                });
        String token = jwtService.generarToken(clienteUsuario);
        var request = get("/api/cliente/datos")
                .cookie(new Cookie(JwtAuthFilter.AUTH_COOKIE_NAME, token));

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @ParameterizedTest(name = "CA-04: Token JWT inválido enviado vía {0} responde 401 Unauthorized")
    @ValueSource(strings = {"header", "cookie"})
    @DisplayName("CA-04: Rechaza tokens inválidos en header o cookie sin provocar error 500")
    void shouldReturnUnauthorized_whenInvalidJwtIsProvidedInHeaderOrCookie(String medium) throws Exception {
        // ARRANGE
        String invalidToken = "token.invalido.firma";
        var request = "header".equals(medium)
                ? get("/api/pedidos").header("Authorization", "Bearer " + invalidToken)
                : get("/api/pedidos").cookie(new Cookie(JwtAuthFilter.AUTH_COOKIE_NAME, invalidToken));

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }
}
