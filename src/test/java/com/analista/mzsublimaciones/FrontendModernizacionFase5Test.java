package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD (AAA) para la Fase 5 del Plan de Modernización UI & Frontend:
 * - Subresource Integrity (SRI sha384) + crossorigin="anonymous" + referrerpolicy="no-referrer" en CDN versionados
 * - Limpieza total de hallazgos JS legacy-scan (.replaceChildren(), guardas IME, toSorted())
 * - Corrección del bug horario UTC-3 en fechas de pagos (obtenerFechaLocalIso)
 * - Extracción de scripts inline a boot-ui.js y endurecimiento CSP sin 'unsafe-inline' en script-src
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendModernizacionFase5Test {

    private static final Path JS_ROOT = Path.of("src/main/resources/static/js").toAbsolutePath();
    private static final Path STOCK_JS_PATH = JS_ROOT.resolve("stock.js");
    private static final Path CALC_JS_PATH = JS_ROOT.resolve("calculadora-admin.js");
    private static final Path DASHBOARD_JS_PATH = JS_ROOT.resolve("dashboard.js");
    private static final Path PAGOS_JS_PATH = JS_ROOT.resolve("pagos.js");
    private static final Path BOOT_UI_JS_PATH = JS_ROOT.resolve("core/boot-ui.js");

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "F5-SRI-01: Ruta {0} protege sus assets CDN versionados con SRI sha384, crossorigin y referrerpolicy")
    @ValueSource(strings = {"/", "/catalogo-personalizado", "/carrito", "/perfil", "/editor", "/admin"})
    @DisplayName("F5-SRI-01: Todos los <script> y <link> CDN versionados incluyen integrity sha384, crossorigin=\"anonymous\" y referrerpolicy=\"no-referrer\"")
    void shouldProtectVersionedCdnResourcesWithSriCorsAndReferrerPolicy_whenRoutesAreRendered(String route) throws Exception {
        // ARRANGE
        Pattern cdnTagPattern = Pattern.compile(
                "<(?:script|link)\\b[^>]*(?:src|href)=\"https://(?:unpkg\\.com|cdnjs\\.cloudflare\\.com)/[^\"]+\"[^>]*>",
                Pattern.CASE_INSENSITIVE
        );

        // ACT
        String html = mockMvc.perform(get(route))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        Matcher matcher = cdnTagPattern.matcher(html);
        int count = 0;
        List<String> unprotected = new ArrayList<>();
        while (matcher.find()) {
            count++;
            String tag = matcher.group();
            boolean hasSri = tag.contains("integrity=\"sha384-");
            boolean hasCors = tag.contains("crossorigin=\"anonymous\"");
            boolean hasReferrer = tag.contains("referrerpolicy=\"no-referrer\"");
            if (!hasSri || !hasCors || !hasReferrer) {
                unprotected.add(tag);
            }
        }
        assertTrue(count > 0, "La ruta " + route + " debe cargar al menos un recurso CDN versionado");
        assertEquals(List.of(), unprotected,
                "Recursos CDN sin SRI/CORS/Referrer-Policy completos en " + route + ": " + unprotected);
    }

    @Test
    @DisplayName("F5-LEGACY-JS-01: Cero .innerHTML = '' en JS estático, guardas IME en stock.js y toSorted() en calculadora-admin.js")
    void shouldUseModernDomClearingImeGuardsAndToSorted_whenJsFilesAreScanned() throws IOException {
        // ARRANGE
        Pattern emptyInnerHtml = Pattern.compile("\\.innerHTML\\s*=\\s*['\"]['\"]\\s*;");
        String stockJs = Files.readString(STOCK_JS_PATH, StandardCharsets.UTF_8);
        String calcJs = Files.readString(CALC_JS_PATH, StandardCharsets.UTF_8);
        List<String> legacyInnerHtmlHits = new ArrayList<>();

        // ACT
        try (Stream<Path> stream = Files.walk(JS_ROOT)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".js"))
                    .forEach(file -> {
                        try {
                            String content = Files.readString(file, StandardCharsets.UTF_8);
                            if (emptyInnerHtml.matcher(content).find()) {
                                legacyInnerHtmlHits.add(JS_ROOT.relativize(file).toString());
                            }
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    });
        }

        // ASSERT
        assertEquals(List.of(), legacyInnerHtmlHits,
                "Ningún archivo JS debe usar .innerHTML = '' (reemplazar por .replaceChildren()): " + legacyInnerHtmlHits);
        assertTrue(stockJs.contains("e.isComposing || e.keyCode === 229"),
                "stock.js debe proteger los handlers Enter con guarda IME (isComposing || keyCode === 229)");
        assertTrue(calcJs.contains(".toSorted(") && !calcJs.contains(".slice().sort("),
                "calculadora-admin.js debe usar .toSorted() en lugar de .slice().sort()");
    }

    @Test
    @DisplayName("F5-DATE-LOCAL-01: Fechas de pago usan fecha local (obtenerFechaLocalIso) evitando desfase UTC-3")
    void shouldFormatLocalIsoDateWithoutUtcShift_whenPagoDateIsInitialized() throws Exception {
        // ARRANGE
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH, StandardCharsets.UTF_8);
        String pagosJs = Files.readString(PAGOS_JS_PATH, StandardCharsets.UTF_8);

        // ACT — verificar ausencia de toISOString().slice(0, 10) y validar helper en Node.js
        assertFalse(dashboardJs.contains("toISOString().slice(0, 10)"),
                "dashboard.js no debe usar toISOString().slice(0, 10)");
        assertFalse(pagosJs.contains("toISOString().slice(0, 10)"),
                "pagos.js no debe usar toISOString().slice(0, 10)");
        assertTrue(dashboardJs.contains("function obtenerFechaLocalIso"),
                "dashboard.js debe definir obtenerFechaLocalIso");

        String nodeScript = """
                const assert = require('assert');
                const fs = require('fs');
                const src = fs.readFileSync(process.argv[1], 'utf8');
                const match = src.match(/function obtenerFechaLocalIso\\([^)]*\\)\\s*\\{[\\s\\S]*?\\n\\}/);
                assert(match, 'Debe existir la función obtenerFechaLocalIso en dashboard.js');
                const fn = new Function(match[0] + '; return obtenerFechaLocalIso;')();
                // 2026-12-04 23:45 hora local (en UTC-3 ya sería 2026-12-05 en UTC)
                const localLateNight = new Date(2026, 11, 4, 23, 45, 0);
                assert.strictEqual(fn(localLateNight), '2026-12-04');
                const localEarlyJan = new Date(2026, 0, 5, 0, 5, 0);
                assert.strictEqual(fn(localEarlyJan), '2026-01-05');
                """;
        Process proc = new ProcessBuilder("node", "-e", nodeScript, DASHBOARD_JS_PATH.toString())
                .redirectErrorStream(true)
                .start();
        String output = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exit = proc.waitFor();

        // ASSERT
        assertEquals(0, exit, "obtenerFechaLocalIso falló en Node.js:\n" + output);
    }

    @ParameterizedTest(name = "F5-CSP-01: Ruta {0} sin scripts inline, carga boot-ui.js y entrega CSP endurecido")
    @ValueSource(strings = {"/", "/catalogo-personalizado", "/carrito", "/perfil", "/editor", "/admin"})
    @DisplayName("F5-CSP-01: Cero <script> inline en HTML, carga de /js/core/boot-ui.js y CSP con object-src 'none', base-uri 'none' y script-src sin unsafe-inline")
    void shouldEliminateInlineScriptsAndSendHardenedCspHeader_whenRoutesAreRendered(String route) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(BOOT_UI_JS_PATH), "Debe existir static/js/core/boot-ui.js");
        Pattern inlineScriptTag = Pattern.compile("<script\\b(?![^>]*\\bsrc=)[^>]*>", Pattern.CASE_INSENSITIVE);

        // ACT
        var mvcResult = mockMvc.perform(get(route))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", allOf(
                        containsString("frame-ancestors 'none'"),
                        containsString("object-src 'none'"),
                        containsString("base-uri 'none'"),
                        containsString("script-src 'self'"),
                        not(containsString("script-src 'self' 'unsafe-inline'"))
                )))
                .andReturn();
        String html = mvcResult.getResponse().getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(html.contains("/js/core/boot-ui.js"),
                "La ruta " + route + " debe cargar /js/core/boot-ui.js");
        assertFalse(inlineScriptTag.matcher(html).find(),
                "La ruta " + route + " no debe contener bloques <script> inline");
    }
}
