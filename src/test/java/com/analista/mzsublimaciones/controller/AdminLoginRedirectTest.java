package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.LoginRequest;
import com.analista.mzsublimaciones.dto.response.AuthResponse;
import com.analista.mzsublimaciones.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ATDD/TDD (AAA) test suite for automatic administrator redirection to /admin upon login.
 * Specifications live in src/test/resources/features/admin_login_redirect.feature.
 */
class AdminLoginRedirectTest {

    private static final Path AUTH_JS_PATH = Path.of("src/main/resources/static/js/modulos/autenticacion.js")
            .toAbsolutePath();

    private static final String DOM_HARNESS_SNIPPET = """
            function createElement(id) {
              const listeners = {};
              return {
                id,
                value: '',
                type: 'password',
                hidden: false,
                required: false,
                disabled: false,
                open: false,
                returnValue: '',
                textContent: '',
                classList: { remove() {}, add() {} },
                setAttribute() {},
                removeAttribute() {},
                hasAttribute() { return false; },
                focus() {},
                reset() {},
                showModal() { this.open = true; },
                close(val) { this.open = false; this.returnValue = val || ''; },
                addEventListener(type, fn) {
                  listeners[type] = listeners[type] || [];
                  listeners[type].push(fn);
                },
                async trigger(type, event = {}) {
                  for (const fn of listeners[type] || []) {
                    await fn(event);
                  }
                }
              };
            }

            const elements = Object.fromEntries([
              'registerBtn', 'registerOverlay', 'registerClose', 'registerForm', 'registerMsg',
              'registerTitle', 'registerSub', 'registerSubmitBtn', 'switchAuthPrompt',
              'switchAuthMode', 'nombreGroup', 'regNombre', 'regEmail', 'regPass', 'toggleRegPassBtn'
            ].map((id) => [id, createElement(id)]));

            global.document = {
              getElementById(id) { return elements[id] || null; }
            };
            """;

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

    @ParameterizedTest(name = "Admin login from {0} resolves redirect to /admin")
    @ValueSource(strings = {"/", "/catalogo-personalizado", "/carrito", "/perfil"})
    @DisplayName("Should resolve admin redirect action and /admin destination when admin authenticates from public routes")
    void shouldResolveAdminRedirectAction_whenAdminAuthenticatesFromPublicRoutes(String originPath) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(AUTH_JS_PATH), "Expected autenticacion.js module to exist");
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);
                const originPath = process.argv[2];

                assert.strictEqual(Auth.ADMIN_PANEL_PATH, '/admin');
                assert.strictEqual(Auth.resolverAccionPostAuth(originPath, 'ADMIN'), 'redirect-admin');
                assert.deepStrictEqual(
                  Auth.resolverDestinoPostAuth(originPath, 'ADMIN', false),
                  { action: 'redirect', url: '/admin' }
                );
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString(), originPath);

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected admin redirect resolution to succeed:\n" + result.output());
    }

    @Test
    @DisplayName("Should stay on current page when admin is already on /admin")
    void shouldStayOnCurrentPage_whenAdminIsAlreadyOnAdminPanel() throws Exception {
        // ARRANGE
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);

                assert.strictEqual(Auth.resolverAccionPostAuth('/admin', 'ADMIN'), 'stay');
                assert.deepStrictEqual(
                  Auth.resolverDestinoPostAuth('/admin', 'ADMIN', false),
                  { action: 'stay', url: null }
                );
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString());

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected admin already on /admin to stay:\n" + result.output());
    }

    @ParameterizedTest(name = "Admin role variant '{0}' normalizes to /admin redirect")
    @ValueSource(strings = {"admin", "  ADMIN  ", "ROLE_ADMIN", " role_admin "})
    @DisplayName("Should normalize ADMIN role variants when resolving post-auth destination")
    void shouldNormalizeAdminRoleVariants_whenResolvingPostAuthDestination(String roleVariant) throws Exception {
        // ARRANGE
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);
                const roleVariant = process.argv[2];

                assert.strictEqual(Auth.resolverAccionPostAuth('/', roleVariant), 'redirect-admin');
                assert.deepStrictEqual(
                  Auth.resolverDestinoPostAuth('/', roleVariant, false),
                  { action: 'redirect', url: '/admin' }
                );
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString(), roleVariant);

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected normalized admin role to redirect to /admin:\n" + result.output());
    }

    @ParameterizedTest(name = "Route {0} with role {1} resolves action {2}")
    @CsvSource({
            "/, CLIENTE, stay",
            "/carrito, CLIENTE, stay",
            "/perfil, CLIENTE, reload",
            "/, EMPLEADO, stay",
            "/perfil, EMPLEADO, reload"
    })
    @DisplayName("Should preserve existing navigation behavior when non-admin user authenticates")
    void shouldPreserveExistingNavigationBehavior_whenNonAdminAuthenticates(
            String originPath,
            String role,
            String expectedAction
    ) throws Exception {
        // ARRANGE
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);
                const originPath = process.argv[2];
                const role = process.argv[3];
                const expectedAction = process.argv[4];

                assert.strictEqual(Auth.resolverAccionPostAuth(originPath, role), expectedAction);
                assert.deepStrictEqual(
                  Auth.resolverDestinoPostAuth(originPath, role, false),
                  { action: expectedAction, url: null }
                );
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString(), originPath, role, expectedAction);

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected non-admin navigation behavior to be preserved:\n" + result.output());
    }

    @ParameterizedTest(name = "Null/empty/unknown inputs ({0}, {1}) safely resolve {2}")
    @CsvSource(
            value = {
                    "'', '', stay",
                    "/, NULL, stay",
                    "/perfil, NULL, reload",
                    "/, GUEST, stay",
                    "NULL, NULL, stay"
            },
            nullValues = "NULL"
    )
    @DisplayName("Should handle null, empty and unknown inputs safely without throwing")
    void shouldHandleNullEmptyAndUnknownInputsSafely_whenResolvingPostAuthDestination(
            String originPath,
            String role,
            String expectedAction
    ) throws Exception {
        // ARRANGE
        String pathArg = originPath == null ? "__NULL__" : originPath;
        String roleArg = role == null ? "__NULL__" : role;
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);
                const rawPath = process.argv[2] === '__NULL__' ? null : process.argv[2];
                const rawRole = process.argv[3] === '__NULL__' ? null : process.argv[3];
                const expectedAction = process.argv[4];

                assert.doesNotThrow(() => {
                  const action = Auth.resolverAccionPostAuth(rawPath, rawRole);
                  const dest = Auth.resolverDestinoPostAuth(rawPath, rawRole, false);
                  assert.strictEqual(action, expectedAction);
                  assert.deepStrictEqual(dest, { action: expectedAction, url: null });
                });
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString(), pathArg, roleArg, expectedAction);

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected defensive handling of null/empty/unknown inputs:\n" + result.output());
    }

    @Test
    @DisplayName("Should prioritize temporary password redirect when debeCambiarClave is true")
    void shouldPrioritizeTemporaryPasswordRedirect_whenDebeCambiarClaveIsTrue() throws Exception {
        // ARRANGE
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);

                assert.deepStrictEqual(
                  Auth.resolverDestinoPostAuth('/', 'ADMIN', true),
                  { action: 'redirect', url: '/clave-temporal' }
                );
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString());

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected temporary password redirect to take precedence:\n" + result.output());
    }

    @Test
    @DisplayName("Should persist session and redirect directly to /admin when admin submits login form")
    void shouldPersistSessionAndRedirectToAdminPanel_whenAdminSubmitsLoginForm() throws Exception {
        // ARRANGE
        String script = DOM_HARNESS_SNIPPET + """
                const assert = require('assert');
                const callOrder = [];
                const assignedUrls = [];
                let reloadCalls = 0;
                const savedSessions = [];

                global.window = {
                  location: {
                    pathname: '/',
                    assign(url) {
                      callOrder.push('assign:' + url);
                      assignedUrls.push(url);
                    },
                    reload() {
                      reloadCalls += 1;
                    }
                  },
                  getUser() { return null; },
                  saveSession(token, user) {
                    callOrder.push('saveSession');
                    savedSessions.push({ token, user });
                  },
                  renderAuth() {},
                  showToast() {},
                  async loginUsuario(email, pass) {
                    assert.strictEqual(email, 'admin@mzsublimaciones.com');
                    assert.strictEqual(pass, 'Admin1234');
                    return {
                      token: 'jwt-admin-999',
                      nombre: 'Administrador',
                      rol: 'ADMIN',
                      debeCambiarClave: false
                    };
                  }
                };

                require(process.argv[1]);
                global.window.openAuthModal('login');
                elements.regEmail.value = 'admin@mzsublimaciones.com';
                elements.regPass.value = 'Admin1234';

                elements.registerForm.trigger('submit', { preventDefault() {} }).then(() => {
                  assert.strictEqual(savedSessions.length, 1, 'Session must be persisted');
                  assert.strictEqual(savedSessions[0].token, 'jwt-admin-999');
                  assert.strictEqual(savedSessions[0].user.rol, 'ADMIN');
                  assert.deepStrictEqual(assignedUrls, ['/admin'], 'Admin must be redirected directly to /admin');
                  assert.strictEqual(reloadCalls, 0, 'Page reload must not be triggered for admin redirect');
                  assert.ok(
                    callOrder.indexOf('saveSession') < callOrder.indexOf('assign:/admin'),
                    'Session must be saved before navigating to /admin'
                  );
                }).catch((err) => {
                  console.error(err);
                  process.exit(1);
                });
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString());

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected admin DOM login submit to redirect to /admin:\n" + result.output());
    }

    @Test
    @DisplayName("Should not persist session or redirect to /admin when admin login fails")
    void shouldNotPersistSessionOrRedirectToAdmin_whenAdminLoginFails() throws Exception {
        // ARRANGE
        String script = DOM_HARNESS_SNIPPET + """
                const assert = require('assert');
                const assignedUrls = [];
                let saveSessionCalls = 0;

                global.window = {
                  location: {
                    pathname: '/',
                    assign(url) { assignedUrls.push(url); },
                    reload() {}
                  },
                  getUser() { return null; },
                  saveSession() { saveSessionCalls += 1; },
                  async loginUsuario() {
                    const err = new Error('Email o contraseña incorrectos.');
                    err.status = 401;
                    throw err;
                  }
                };

                require(process.argv[1]);
                global.window.openAuthModal('login');
                elements.regEmail.value = 'admin@mzsublimaciones.com';
                elements.regPass.value = 'WrongPass';

                elements.registerForm.trigger('submit', { preventDefault() {} }).then(() => {
                  assert.strictEqual(saveSessionCalls, 0, 'Session must not be saved on failed login');
                  assert.deepStrictEqual(assignedUrls, [], 'Browser must not redirect on failed login');
                  assert.strictEqual(elements.registerMsg.textContent, 'Email o contraseña incorrectos.');
                }).catch((err) => {
                  console.error(err);
                  process.exit(1);
                });
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, AUTH_JS_PATH.toString());

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected failed admin login not to redirect:\n" + result.output());
    }

    @Test
    @DisplayName("Should return ADMIN role payload and HttpOnly JWT cookie when admin login succeeds")
    void shouldReturnAdminRoleAndAuthCookie_whenAdminLoginEndpointSucceeds() throws Exception {
        // ARRANGE
        LoginRequest request = new LoginRequest("admin@mzsublimaciones.com", "Admin1234");
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthResponse("jwt-admin-123", "Administrador", "ADMIN", false));

        // ACT
        ResultActions result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-admin-123"))
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.debeCambiarClave").value(false))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("MZ_AUTH_TOKEN=jwt-admin-123")));
    }

    @Test
    @DisplayName("Should return 401 Unauthorized without auth cookie when admin login credentials are invalid")
    void shouldReturnUnauthorizedWithoutCookie_whenAdminLoginCredentialsAreInvalid() throws Exception {
        // ARRANGE
        LoginRequest request = new LoginRequest("admin@mzsublimaciones.com", "WrongPass");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos."));

        // ACT
        ResultActions result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // ASSERT
        result.andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.error").value("Email o contraseña incorrectos."));
    }

    private NodeRunResult runNodeScript(String script, String... args) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add("node");
        cmd.add("-e");
        cmd.add(script);
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new NodeRunResult(exitCode, output);
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
