package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.AuthController;
import com.analista.mzsublimaciones.Controller.MobilePagoRetornoController;
import com.analista.mzsublimaciones.Controller.PublicTallerController;
import com.analista.mzsublimaciones.Dto.AuthSessionDto;
import com.analista.mzsublimaciones.Dto.MpPreferenciaCreada;
import com.analista.mzsublimaciones.Dto.MpPreferenciaRequest;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.AuthService;
import com.analista.mzsublimaciones.Service.HttpMercadoPagoCheckoutProClient;
import com.analista.mzsublimaciones.Service.JwtService;
import com.analista.mzsublimaciones.Service.MobileReturnUrlValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit test suite for Mobile Backend Support (Phase 0.5) following ATDD and AAA pattern.
 * Covers /api/auth/me, /api/publico/taller, MobileReturnUrlValidator, /app/pago-retorno,
 * and mobile back_urls in HttpMercadoPagoCheckoutProClient.
 */
class MobileSupportUnitTest {

    @Test
    @DisplayName("Fase 0.5: GET /api/auth/me retorna sesión del usuario autenticado sin exponer password")
    void shouldReturnCurrentSessionWithoutPassword_whenAuthenticatedUserRequestsAuthMe() throws Exception {
        // ARRANGE
        AuthService authService = mock(AuthService.class);
        when(authService.obtenerSesionActual("ana@mz.com"))
                .thenReturn(new AuthSessionDto(7L, "Ana", "ana@mz.com", "CLIENTE", true));
        AuthController controller = new AuthController(authService, false, 86400000L);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        var auth = new UsernamePasswordAuthenticationToken("ana@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(get("/api/auth/me").principal(auth));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.id").value(7))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.nombre").value("Ana"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.email").value("ana@mz.com"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.rol").value("CLIENTE"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.activo").value(true))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    @DisplayName("Fase 0.5: GET /api/auth/me responde 401 cuando no existe principal autenticado")
    void shouldReturnUnauthorized_whenAnonymousRequestsAuthMe() throws Exception {
        // ARRANGE
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService, false, 86400000L);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/auth/me"));

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Fase 0.5: AuthService.obtenerSesionActual rechaza con 403 cuenta deshabilitada")
    void shouldThrowForbidden_whenAccountIsDisabledInObtenerSesionActual() {
        // ARRANGE
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hashed", Rol.CLIENTE);
        usuario.setId(7L);
        usuario.setActivo(false);
        when(usuarioRepository.findByEmail("ana@mz.com")).thenReturn(Optional.of(usuario));
        AuthService authService = new AuthService(
                usuarioRepository,
                mock(ClienteRepository.class),
                mock(PasswordEncoder.class),
                mock(JwtService.class),
                mock(AuthenticationManager.class)
        );

        // ACT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.obtenerSesionActual("ana@mz.com")
        );

        // ASSERT
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    @DisplayName("Fase 0.5: GET /api/publico/taller expone dirección, coordenadas y enlaces de mapa con zoom acotado")
    void shouldReturnPublicWorkshopLocationMetadata_whenRequested() throws Exception {
        // ARRANGE
        PublicTallerController controller = new PublicTallerController(
                "Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina",
                -27.4472927,
                -58.9669976,
                25
        );
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/publico/taller"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.address")
                        .value("Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.lat").value(-27.4472927))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.lng").value(-58.9669976))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.zoom").value(19))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.openStreetMapUrl")
                        .value(containsString("openstreetmap.org")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.googleMapsUrl")
                        .value(containsString("google.com/maps/search")));
    }

    @ParameterizedTest(name = "Fase 0.5: URL móvil rechazada por open-redirect o esquema inválido: {0}")
    @ValueSource(strings = {
            "https://evil.com/phish",
            "http://evil.com/steal",
            "javascript:alert(1)",
            "data:text/html,hola",
            "mzsublimaciones://pago\r\nSet-Cookie: a=b",
            "otroesquema://callback"
    })
    @DisplayName("Fase 0.5: MobileReturnUrlValidator rechaza esquemas no permitidos o inyección CRLF")
    void shouldRejectDisallowedOrMaliciousMobileReturnUrl_whenValidating(String candidate) {
        // ARRANGE
        MobileReturnUrlValidator validator = new MobileReturnUrlValidator(true);

        // ACT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> validator.validarYNormalizar(candidate)
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    @DisplayName("Fase 0.5: MobileReturnUrlValidator bloquea exp:// en producción y lo permite en desarrollo")
    void shouldEnforceExpoGoSchemePolicy_whenAllowExpoGoToggleChanges() {
        // ARRANGE
        String expoGoUrl = "exp://192.168.1.20:8081/--/pago-retorno";
        MobileReturnUrlValidator prodValidator = new MobileReturnUrlValidator(false);
        MobileReturnUrlValidator devValidator = new MobileReturnUrlValidator(true);

        // ACT
        ResponseStatusException prodException = assertThrows(
                ResponseStatusException.class,
                () -> prodValidator.validarYNormalizar(expoGoUrl)
        );
        String devValidated = devValidator.validarYNormalizar(expoGoUrl);

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, prodException.getStatusCode());
        assertEquals(expoGoUrl, devValidated);
    }

    @Test
    @DisplayName("Fase 0.5: GET /app/pago-retorno redirige 302 al deep link móvil con pago y pedidoId")
    void shouldRedirectToValidatedMobileDeepLink_whenBridgeEndpointIsCalled() throws Exception {
        // ARRANGE
        MobileReturnUrlValidator validator = new MobileReturnUrlValidator(true);
        MobilePagoRetornoController controller = new MobilePagoRetornoController(validator);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/app/pago-retorno")
                .param("pago", "aprobado")
                .param("pedidoId", "42")
                .param("redirect", "exp://192.168.1.20:8081/--/pago-retorno"));

        // ASSERT
        result.andExpect(status().isFound())
                .andExpect(header().string(
                        HttpHeaders.LOCATION,
                        "exp://192.168.1.20:8081/--/pago-retorno?pago=aprobado&pedidoId=42"
                ))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    @DisplayName("Fase 0.5: GET /app/pago-retorno devuelve 400 ante intento de open redirect")
    void shouldReturnBadRequest_whenBridgeEndpointReceivesExternalHttpsRedirect() throws Exception {
        // ARRANGE
        MobileReturnUrlValidator validator = new MobileReturnUrlValidator(true);
        MobilePagoRetornoController controller = new MobilePagoRetornoController(validator);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/app/pago-retorno")
                .param("pago", "aprobado")
                .param("pedidoId", "42")
                .param("redirect", "https://attacker.example/steal"));

        // ASSERT
        result.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Fase 0.5: HttpMercadoPagoCheckoutProClient usa back_urls hacia /app/pago-retorno cuando recibe mobileReturnUrl")
    void shouldBuildBridgeBackUrls_whenMobileReturnUrlIsProvidedToMercadoPagoClient() {
        // ARRANGE
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        MobileReturnUrlValidator validator = new MobileReturnUrlValidator(true);
        HttpMercadoPagoCheckoutProClient client = new HttpMercadoPagoCheckoutProClient(
                builder,
                "TEST-ACCESS-TOKEN",
                "https://tienda.mzsublimaciones.com",
                true,
                validator
        );

        server.expect(requestTo("https://api.mercadopago.com/checkout/preferences"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.back_urls.success").value(containsString("/app/pago-retorno?pago=aprobado&pedidoId=99&redirect=")))
                .andExpect(jsonPath("$.back_urls.pending").value(containsString("/app/pago-retorno?pago=pendiente&pedidoId=99&redirect=")))
                .andExpect(jsonPath("$.back_urls.failure").value(containsString("/app/pago-retorno?pago=rechazado&pedidoId=99&redirect=")))
                .andRespond(withSuccess(
                        "{\"id\":\"pref-mobile-99\",\"init_point\":\"https://mp.com/prod\",\"sandbox_init_point\":\"https://sandbox.mp.com/99\"}",
                        MediaType.APPLICATION_JSON
                ));

        MpPreferenciaRequest request = new MpPreferenciaRequest(
                99,
                "MZ-2026-MOBILE",
                "MZ Sublimaciones MZ-2026-MOBILE (Seña 50%)",
                new BigDecimal("15000.00"),
                TipoPago.SENA_50,
                "Ana Pérez",
                "ana@mz.com",
                "mzsublimaciones://pago-retorno"
        );

        // ACT
        MpPreferenciaCreada preferencia = client.crearPreferencia(request);

        // ASSERT
        server.verify();
        assertEquals("pref-mobile-99", preferencia.preferenceId());
        assertTrue(preferencia.initPoint().contains("sandbox.mp.com/99"));
    }
}
