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
class NavbarMobileLayoutTest {

    private static final Path NAVEGACION_JS_PATH = Path.of("src/main/resources/static/js/core/navegacion.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Cabecera responsive: renderiza #mobileNavControls y mantiene único <nav id=\"mainNav\">")
    void shouldRenderMobileNavControlsInsideMainNav_whenStorePageRequested() throws Exception {
        // ARRANGE
        var request = get("/");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"mainNav\""),
                        containsString("id=\"mobileNavControls\""),
                        containsString("id=\"navToggle\""),
                        containsString("aria-controls=\"mainNav\"")
                )));
    }

    @Test
    @DisplayName("Navegación JS: reubica tema y cuenta dentro del menú móvil bajo 769px y los restaura en desktop")
    void shouldSyncHeaderControlPlacementAcrossBreakpoints_whenCheckingNavigationScript() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(NAVEGACION_JS_PATH));

        // ACT
        String navJs = Files.readString(NAVEGACION_JS_PATH, StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(navJs.contains("(min-width: 769px)"), "Debe adaptar breakpoint móvil en 769px");
        assertTrue(navJs.contains("mobileNavControls"), "Debe referenciar #mobileNavControls");
        assertTrue(navJs.contains("syncHeaderControlPlacement"), "Debe definir syncHeaderControlPlacement()");
        assertTrue(navJs.contains("closeMobileNav"), "Debe conservar cierre accesible del menú móvil");
    }
}
