package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 * Suite ATDD/TDD (AAA) para la Fase 6 del Plan de Modernización UI & Frontend:
 * - Fragmento compartido head-comun.html + <meta name="description"> único en cada vista
 * - Pulido editorial de inicio.html (sin techniques-grid vacío ni typo "para usar estampar")
 * - Semántica <search class="search-box"> consistente en las 4 vistas con búsqueda de /admin
 * - Reemplazo de estilos inline en barras, alertas y formulario de pagos por atributo hidden y clases CSS
 * - Limpieza de referencias muertas en dashboard.js (reportes / pedFotoDiseno)
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendModernizacionFase6Test {

    private static final Path HEAD_COMUN_PATH = Path.of("src/main/resources/templates/componentes/head-comun.html").toAbsolutePath();
    private static final Path DASHBOARD_JS_PATH = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();
    private static final Path PAGOS_HTML_PATH = Path.of("src/main/resources/templates/admin/secciones/pagos.html").toAbsolutePath();
    private static final Path PEDIDOS_HTML_PATH = Path.of("src/main/resources/templates/admin/secciones/pedidos.html").toAbsolutePath();
    private static final Path BARRA_HTML_PATH = Path.of("src/main/resources/templates/admin/componentesAdmin/barra-lateral.html").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "F6-HEAD-01: Ruta {0} incluye <meta name=\"description\"> descriptivo vía head-comun.html")
    @ValueSource(strings = {"/", "/catalogo-personalizado", "/catalogo-basicos", "/carrito", "/perfil", "/editor", "/admin"})
    @DisplayName("F6-HEAD-01: Todas las páginas comparten head-comun.html y declaran <meta name=\"description\"> no vacío")
    void shouldUseSharedHeadFragmentAndProvideMetaDescription_whenPagesAreRendered(String route) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(HEAD_COMUN_PATH), "Debe existir templates/componentes/head-comun.html");
        Pattern metaDescPattern = Pattern.compile("<meta\\s+name=\"description\"\\s+content=\"([^\"]{20,})\"");

        // ACT
        String html = mockMvc.perform(get(route))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        Matcher m = metaDescPattern.matcher(html);
        assertTrue(m.find(), "La ruta " + route + " debe incluir un <meta name=\"description\"> descriptivo (>= 20 chars)");
    }

    @Test
    @DisplayName("F6-HOME-01: inicio.html elimina .techniques-grid vacío y corrige el typo editorial")
    void shouldCleanEmptyContainerAndTypoInHome_whenHomeIsRendered() throws Exception {
        // ARRANGE & ACT & ASSERT
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("class=\"techniques-grid\"")),
                        not(containsString("para usar estampar")),
                        containsString("listos para estampar")
                )));
    }

    @Test
    @DisplayName("F6-ADMIN-CLEAN-01: /admin usa <search class=\"search-box\"> en las 4 vistas, reemplaza inline styles y retira referencias muertas")
    void shouldUseSearchLandmarksRemoveInlineStylesAndCleanDeadRefsInAdmin_whenAdminIsRendered() throws Exception {
        // ARRANGE
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH, StandardCharsets.UTF_8);
        String pagosHtml = Files.readString(PAGOS_HTML_PATH, StandardCharsets.UTF_8);
        String pedidosHtml = Files.readString(PEDIDOS_HTML_PATH, StandardCharsets.UTF_8);
        String barraHtml = Files.readString(BARRA_HTML_PATH, StandardCharsets.UTF_8);

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT — Las 4 cajas de búsqueda (pedidos, stock, packs, clientes) usan <search class="search-box">
        Matcher searchMatcher = Pattern.compile("<search\\s+class=\"search-box\"").matcher(adminHtml);
        int searchCount = 0;
        while (searchMatcher.find()) searchCount++;
        assertEquals(4, searchCount, "Las 4 vistas con buscador en /admin deben usar <search class=\"search-box\">");
        assertFalse(adminHtml.contains("<div class=\"search-box\""), "No deben quedar <div class=\"search-box\"> en /admin");

        // ASSERT — Cero style="..." inline en barra-lateral.html, pedidos.html y pagos.html
        assertFalse(barraHtml.contains("style=\""), "barra-lateral.html no debe contener estilos inline");
        assertFalse(pedidosHtml.contains("style=\""), "pedidos.html no debe contener estilos inline");
        assertFalse(pagosHtml.contains("style=\""), "pagos.html no debe contener estilos inline");

        // ASSERT — Referencias muertas eliminadas de dashboard.js y archivos huérfanos de reportes eliminados
        assertFalse(dashboardJs.contains("renderReportChart"), "dashboard.js no debe referenciar renderReportChart muerto");
        assertFalse(dashboardJs.contains("renderFinanzas"), "dashboard.js no debe referenciar renderFinanzas muerto");
        assertFalse(dashboardJs.contains("renderRanking"), "dashboard.js no debe referenciar renderRanking muerto");
        assertFalse(dashboardJs.contains("pedFotoDiseno"), "dashboard.js no debe referenciar pedFotoDiseno inexistente");
        assertFalse(dashboardJs.contains("reportes:"), "titles en dashboard.js no debe contener vista reportes retirada");
        assertFalse(Files.exists(Path.of("src/main/resources/templates/admin/secciones/reportes.html")),
                "El fragmento huérfano reportes.html debe estar eliminado");
        assertFalse(Files.exists(Path.of("src/main/resources/static/js/reportes.js")),
                "El script huérfano reportes.js debe estar eliminado");
    }
}
