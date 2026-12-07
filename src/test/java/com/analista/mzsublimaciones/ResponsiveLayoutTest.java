package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ResponsiveLayoutTest {

    private static final Path TIENDA_CSS_PATH = Path.of("src/main/resources/static/css/tienda.css").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css").toAbsolutePath();
    private static final Path CARRITO_CSS_PATH = Path.of("src/main/resources/static/css/carrito.css").toAbsolutePath();
    private static final Path CAMBIAR_CLAVE_JS_PATH = Path.of("src/main/resources/static/js/cambiar-clave-temporal.js").toAbsolutePath();
    private static final Path CLIENTES_JS_PATH = Path.of("src/main/resources/static/js/clientes.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("/clave-temporal renderiza formulario accesible conforme a modern-web-guidance")
    void shouldRenderAccessibleTemporaryPasswordPage_whenClaveTemporalRequested() throws Exception {
        // ARRANGE
        var request = get("/clave-temporal");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        String html = result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"claveTemporalForm\""),
                        containsString("id=\"claveTemporalRules\""),
                        containsString("id=\"nuevaPassword\""),
                        containsString("id=\"confirmarPassword\""),
                        containsString("autocomplete=\"new-password\""),
                        containsString("aria-invalid=\"false\""),
                        containsString("data-error=\"nuevaPasswordError\""),
                        containsString("data-error=\"confirmarPasswordError\""),
                        containsString("aria-pressed=\"false\""),
                        containsString("js/cambiar-clave-temporal.js")
                )))
                .andReturn()
                .getResponse()
                .getContentAsString();

        int rulesIdx = html.indexOf("id=\"claveTemporalRules\"");
        int inputIdx = html.indexOf("id=\"nuevaPassword\"");
        assertTrue(rulesIdx >= 0 && inputIdx > rulesIdx,
                "Las reglas de contraseña deben ubicarse antes del input para no quedar ocultas bajo teclados móviles");
    }

    @Test
    @DisplayName("Panel /admin incluye botón de blanqueo de clave en drawer de cliente")
    void shouldRenderPasswordResetTriggerInClientDrawer_whenAdminPageRequested() throws Exception {
        // ARRANGE
        var request = get("/admin");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"drawerBlanquearClave\""),
                        containsString("id=\"drawerBlanquearAviso\"")
                )));
    }

    @Test
    @DisplayName("Estilos y scripts: emplean dvh/dvw, validación tras interacción y endpoint de blanqueo")
    void shouldContainModernResponsiveCssAndAuthResetContracts_whenAssetsChecked() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(TIENDA_CSS_PATH));
        assertTrue(Files.exists(ADMIN_CSS_PATH));
        assertTrue(Files.exists(CARRITO_CSS_PATH));
        assertTrue(Files.exists(CAMBIAR_CLAVE_JS_PATH));
        assertTrue(Files.exists(CLIENTES_JS_PATH));

        // ACT
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);
        String carritoCss = Files.readString(CARRITO_CSS_PATH, StandardCharsets.UTF_8);
        String cambiarClaveJs = Files.readString(CAMBIAR_CLAVE_JS_PATH, StandardCharsets.UTF_8);
        String clientesJs = Files.readString(CLIENTES_JS_PATH, StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(tiendaCss.contains(".mobile-nav-controls"), "tienda.css debe estilar .mobile-nav-controls");
        assertTrue(tiendaCss.contains(":user-invalid"), "tienda.css debe usar :user-invalid");
        assertTrue(tiendaCss.contains("dvh") || tiendaCss.contains("dvw"), "tienda.css debe usar unidades dinámicas dvh/dvw");
        assertTrue(adminCss.contains("dvh") || adminCss.contains("dvw"), "admin.css debe usar unidades dinámicas dvh/dvw");
        assertTrue(carritoCss.contains("dvh") || carritoCss.contains("dvw"), "carrito.css debe usar unidades dinámicas dvh/dvw");
        assertTrue(cambiarClaveJs.contains("/api/auth/cambiar-clave-temporal"), "cambiar-clave-temporal.js debe enviar al endpoint");
        assertTrue(clientesJs.contains("/blanquear-clave"), "clientes.js debe invocar /blanquear-clave");
    }
}
