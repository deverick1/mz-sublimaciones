package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.AuthController;
import com.analista.mzsublimaciones.Dto.AuthResponse;
import com.analista.mzsublimaciones.Dto.CambioClaveTemporalRequest;
import com.analista.mzsublimaciones.Dto.LoginRequest;
import com.analista.mzsublimaciones.Dto.RegistroRequest;
import com.analista.mzsublimaciones.Service.AuthService;
import com.analista.mzsublimaciones.Service.BlanqueoClaveService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit test suite for {@link AuthController} following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-03 of [M01].
 */
class AuthControllerTest {

    private AuthService authService;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        objectMapper = new ObjectMapper();
        AuthController controller = new AuthController(authService, false, 86400000L);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("CA-03: Login exitoso retorna AuthResponse JSON y establece cookie HttpOnly MZ_AUTH_TOKEN")
    void shouldSetHttpOnlyCookieAndReturnAuthResponse_whenLoginSucceeds() throws Exception {
        // ARRANGE
        LoginRequest request = new LoginRequest("ana@mz.com", "secreto");
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthResponse("jwt-login-123", "Ana", "CLIENTE"));

        // ACT
        ResultActions result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-login-123"))
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("MZ_AUTH_TOKEN=jwt-login-123"),
                        containsString("HttpOnly"),
                        containsString("Path=/"),
                        containsString("SameSite=Lax")
                )));
    }

    @Test
    @DisplayName("CA-03: Registro exitoso retorna AuthResponse JSON y establece cookie HttpOnly MZ_AUTH_TOKEN")
    void shouldSetHttpOnlyCookieAndReturnAuthResponse_whenRegistroSucceeds() throws Exception {
        // ARRANGE
        RegistroRequest request = new RegistroRequest("Ana", "Gómez", "ana@mz.com", "1155667788", "secreto123");
        when(authService.registrar(any(RegistroRequest.class)))
                .thenReturn(new AuthResponse("jwt-reg-123", "Ana", "CLIENTE"));

        // ACT
        ResultActions result = mockMvc.perform(post("/api/auth/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-reg-123"))
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("MZ_AUTH_TOKEN=jwt-reg-123"),
                        containsString("HttpOnly"),
                        containsString("Path=/"),
                        containsString("SameSite=Lax")
                )));
    }

    @Test
    @DisplayName("CA-03: Logout expira la cookie HttpOnly MZ_AUTH_TOKEN con Max-Age=0")
    void shouldClearAuthCookie_whenLogoutIsRequested() throws Exception {
        // ARRANGE
        var request = post("/api/auth/logout");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("MZ_AUTH_TOKEN="),
                        containsString("Max-Age=0"),
                        containsString("HttpOnly"),
                        containsString("Path=/")
                )));
    }

    @Test
    @DisplayName("CA-03: Incluye atributo Secure en la cookie cuando cookieSecure está habilitado")
    void shouldIncludeSecureAttributeInCookie_whenCookieSecureIsEnabled() throws Exception {
        // ARRANGE
        AuthController secureController = new AuthController(authService, true, 86400000L);
        MockMvc secureMockMvc = MockMvcBuilders.standaloneSetup(secureController).build();
        LoginRequest request = new LoginRequest("ana@mz.com", "secreto");
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthResponse("jwt-secure-123", "Ana", "CLIENTE"));

        // ACT
        ResultActions result = secureMockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("MZ_AUTH_TOKEN=jwt-secure-123"),
                        containsString("Secure")
                )));
    }

    @Test
    @DisplayName("Cambio de clave temporal: actualiza contraseña, rota cookie HttpOnly y retorna nuevo JWT")
    void shouldRotateJwtCookieAndReturnAuthResponse_whenTemporaryPasswordChanged() throws Exception {
        // ARRANGE
        BlanqueoClaveService blanqueoClaveService = mock(BlanqueoClaveService.class);
        AuthController controllerWithReset = new AuthController(authService, blanqueoClaveService, false, 86400000L);
        MockMvc resetMockMvc = MockMvcBuilders.standaloneSetup(controllerWithReset).build();
        CambioClaveTemporalRequest req = new CambioClaveTemporalRequest("NuevaClave123", "NuevaClave123");

        when(authService.emitirTokenTrasCambioClave("ana@mz.com"))
                .thenReturn(new AuthResponse("jwt-rotado-456", "Ana", "CLIENTE", false));

        // ACT
        ResultActions result = resetMockMvc.perform(post("/api/auth/cambiar-clave-temporal")
                .principal(new TestingAuthenticationToken("ana@mz.com", null, "ROLE_CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));

        // ASSERT
        verify(blanqueoClaveService).cambiarClaveTemporal("ana@mz.com", "NuevaClave123", "NuevaClave123");
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-rotado-456"))
                .andExpect(jsonPath("$.debeCambiarClave").value(false))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("MZ_AUTH_TOKEN=jwt-rotado-456")));
    }
}
