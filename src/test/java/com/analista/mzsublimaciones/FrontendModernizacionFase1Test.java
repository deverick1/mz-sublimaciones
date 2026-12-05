package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD (AAA) para la Fase 1 del Plan de Modernización UI & Frontend:
 * - Alineación CSS y delegación de eventos en /carrito (sin onclick inline)
 * - Corrección de tokens semánticos en .pack-status-pill (admin.css)
 * - Consistencia de .studio-flow / .flow-step en modo oscuro automático del SO
 * - Autofill, toggle de contraseña, botón semántico y retención de ruta en Auth + Checkout
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendModernizacionFase1Test {

    private static final Path CARRITO_JS_PATH = Path.of("src/main/resources/static/js/carrito.js").toAbsolutePath();
    private static final Path CARRITO_CSS_PATH = Path.of("src/main/resources/static/css/carrito.css").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css").toAbsolutePath();
    private static final Path TOKENS_CSS_PATH = Path.of("src/main/resources/static/css/tokens.css").toAbsolutePath();
    private static final Path TIENDA_CSS_PATH = Path.of("src/main/resources/static/css/tienda.css").toAbsolutePath();
    private static final Path AUTH_JS_PATH = Path.of("src/main/resources/static/js/modulos/autenticacion.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("F1-CART-01: carrito.js elimina onclick inline, agrega a11y y alinea clases con carrito.css")
    void shouldEliminateInlineHandlersAndAlignCartClassesWithCss_whenCartAssetsAreInspected() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(CARRITO_JS_PATH), "Debe existir static/js/carrito.js");
        assertTrue(Files.exists(CARRITO_CSS_PATH), "Debe existir static/css/carrito.css");

        // ACT
        String carritoJs = Files.readString(CARRITO_JS_PATH, StandardCharsets.UTF_8);
        String carritoCss = Files.readString(CARRITO_CSS_PATH, StandardCharsets.UTF_8);

        // ASSERT
        assertFalse(carritoJs.contains("onclick="), "carrito.js no debe usar handlers onclick inline");
        assertTrue(carritoJs.contains("data-cart-action="), "carrito.js debe delegar acciones con data-cart-action");
        assertTrue(carritoJs.contains("data-item-id="), "carrito.js debe identificar ítems con data-item-id");
        assertTrue(carritoJs.contains("class=\"qty-input") && carritoJs.contains("aria-label=\"Cantidad"),
                "El input de cantidad debe incluir aria-label accesible");
        assertTrue(carritoJs.contains("btn-delete-item") && carritoJs.contains("<svg aria-hidden=\"true\" width=\"18\""),
                "El SVG decorativo del botón eliminar debe declarar aria-hidden=\"true\"");

        assertTrue(carritoCss.contains(".qty-input"), "carrito.css debe estilizar .qty-input");
        assertTrue(carritoCss.contains(".btn-delete-item"), "carrito.css debe estilizar .btn-delete-item");
        assertTrue(carritoCss.contains(".cart-item-price-col"), "carrito.css debe estilizar .cart-item-price-col");
        assertTrue(carritoCss.contains(".cart-item-unit-label"), "carrito.css debe estilizar .cart-item-unit-label");
    }

    @Test
    @DisplayName("F1-CART-02: /carrito expone enlace claro a prendas lisas (/catalogo-basicos) y botón de login in-place en checkout")
    void shouldExposeBasicosLinkAndInPlaceCheckoutLoginButton_whenCarritoIsRendered() throws Exception {
        // ARRANGE
        var req = get("/carrito");

        // ACT
        var res = mockMvc.perform(req);

        // ASSERT
        res.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/catalogo-basicos\""),
                        containsString("href=\"/catalogo-general\""),
                        containsString("<button type=\"button\" class=\"checkout-login-link\" id=\"checkoutLoginBtn\""),
                        not(containsString("<a href=\"/\" class=\"checkout-login-link\"")),
                        not(containsString("sin registrarte"))
                )));
    }

    @Test
    @DisplayName("F1-ADM-01: admin.css usa tokens --success/--warning definidos en .pack-status-pill sin --ok/--warn rotos")
    void shouldUseDefinedSuccessAndWarningTokensInPackStatusPill_whenAdminCssIsInspected() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(ADMIN_CSS_PATH), "Debe existir static/css/admin.css");

        // ACT
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);

        // ASSERT
        assertFalse(adminCss.contains("var(--ok-soft)"), "admin.css no debe referenciar --ok-soft indefinida");
        assertFalse(adminCss.contains("var(--ok)"), "admin.css no debe referenciar --ok indefinida");
        assertFalse(adminCss.contains("var(--warn-soft)"), "admin.css no debe referenciar --warn-soft indefinida");
        assertFalse(adminCss.contains("var(--warn)"), "admin.css no debe referenciar --warn indefinida");
        assertTrue(adminCss.contains(".pack-status-pill.is-published")
                && adminCss.contains("background: var(--success-soft);"),
                ".pack-status-pill.is-published debe usar --success-soft");
        assertTrue(adminCss.contains(".pack-status-pill.is-draft")
                && adminCss.contains("background: var(--warning-soft);"),
                ".pack-status-pill.is-draft debe usar --warning-soft");
    }

    @Test
    @DisplayName("F1-THEME-01: .studio-flow y .flow-step centralizan tokens claro/oscuro en tokens.css sin prefers-color-scheme duplicado en tienda.css")
    void shouldCentralizeStudioFlowAndFlowStepTokensInTokensCss_whenStylesheetsAreInspected() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(TOKENS_CSS_PATH), "Debe existir static/css/tokens.css");
        assertTrue(Files.exists(TIENDA_CSS_PATH), "Debe existir static/css/tienda.css");

        // ACT
        String tokensCss = Files.readString(TOKENS_CSS_PATH, StandardCharsets.UTF_8);
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(tokensCss.contains("--studio-flow-bg:"), "tokens.css debe definir --studio-flow-bg");
        assertTrue(tokensCss.contains("--flow-step-bg:"), "tokens.css debe definir --flow-step-bg");
        assertTrue(tokensCss.contains("--flow-step-border:"), "tokens.css debe definir --flow-step-border");
        assertTrue(tiendaCss.contains("background: var(--studio-flow-bg);"), "tienda.css debe consumir --studio-flow-bg");
        assertTrue(tiendaCss.contains("background: var(--flow-step-bg);"), "tienda.css debe consumir --flow-step-bg");
        assertFalse(tiendaCss.contains("@media (prefers-color-scheme: dark)"),
                "tienda.css no debe duplicar @media (prefers-color-scheme: dark) por componente");
        assertTrue(tiendaCss.contains("::-ms-reveal"),
                "tienda.css debe ocultar ::-ms-reveal en .password-input-wrap para evitar doble ojo en Edge");
    }

    @Test
    @DisplayName("F1-AUTH-01: Modal de autenticación usa new-password por defecto, username+spellcheck=false, toggle de contraseña y <button> de cambio de modo")
    void shouldRenderAccessibleAuthFormWithAutofillAndPasswordToggle_whenPublicPageIsRendered() throws Exception {
        // ARRANGE
        var req = get("/");

        // ACT
        var res = mockMvc.perform(req);

        // ASSERT
        res.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"regEmail\""),
                        containsString("autocomplete=\"username\""),
                        containsString("spellcheck=\"false\""),
                        containsString("id=\"regPass\""),
                        containsString("autocomplete=\"new-password\""),
                        containsString("id=\"toggleRegPassBtn\""),
                        containsString("aria-pressed=\"false\""),
                        containsString("aria-controls=\"regPass\""),
                        containsString("id=\"registerMsg\" role=\"status\" aria-live=\"polite\""),
                        containsString("<button type=\"button\" class=\"link-btn\" id=\"switchAuthMode\""),
                        not(containsString("<a href=\"#\" id=\"switchAuthMode\""))
                )));
    }

    @Test
    @DisplayName("F1-AUTH-02: autenticacion.js alterna autocomplete new-password/current-password, evita innerHTML y conserva la ruta actual tras autenticar")
    void shouldTogglePasswordAutocompleteAndPreserveCurrentRouteAfterAuth_whenAuthModuleIsEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(AUTH_JS_PATH), "Debe existir static/js/modulos/autenticacion.js");
        String authJs = Files.readString(AUTH_JS_PATH, StandardCharsets.UTF_8);

        // ASSERT estático
        assertFalse(authJs.contains("switchAuthText.innerHTML"),
                "autenticacion.js no debe inyectar switchAuthMode con innerHTML");
        assertFalse(authJs.contains("window.location.href = '/'"),
                "autenticacion.js no debe redirigir forzosamente a '/' tras login o registro");
        assertTrue(authJs.contains("mz:auth-changed"),
                "autenticacion.js debe notificar cambios de autenticación mediante evento mz:auth-changed");

        // ACT — validación unitaria en Node.js
        String script = """
                const assert = require('assert');
                const Auth = require(process.argv[1]);

                assert.strictEqual(typeof Auth.resolverConfigModoAuth, 'function');
                assert.strictEqual(typeof Auth.resolverAccionPostAuth, 'function');

                const regCfg = Auth.resolverConfigModoAuth('register');
                assert.strictEqual(regCfg.passwordAutocomplete, 'new-password');
                assert.strictEqual(regCfg.nombreRequired, true);
                assert.strictEqual(regCfg.ocultarNombreGroup, false);

                const loginCfg = Auth.resolverConfigModoAuth('login');
                assert.strictEqual(loginCfg.passwordAutocomplete, 'current-password');
                assert.strictEqual(loginCfg.nombreRequired, false);
                assert.strictEqual(loginCfg.ocultarNombreGroup, true);

                assert.strictEqual(Auth.resolverAccionPostAuth('/carrito'), 'stay');
                assert.strictEqual(Auth.resolverAccionPostAuth('/catalogo-personalizado'), 'stay');
                assert.strictEqual(Auth.resolverAccionPostAuth('/'), 'stay');
                assert.strictEqual(Auth.resolverAccionPostAuth('/perfil'), 'reload');
                """;

        NodeRunResult run = ejecutarScriptNode(script, AUTH_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo validando helpers de autenticacion.js en Node:\n" + run.output());
    }

    private NodeRunResult ejecutarScriptNode(String script, String... args) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add("node");
        cmd.add("-e");
        cmd.add(script);
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = p.waitFor();
        return new NodeRunResult(exitCode, output);
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
