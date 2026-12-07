package com.analista.mzsublimaciones;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test suite verifying Thymeleaf view rendering and static JS integrity following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-05 of [SEG-01] / [RNF-01].
 */
@SpringBootTest
@AutoConfigureMockMvc
class ViewRenderingTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "CA-05: Ruta {0} responde HTTP 200 OK")
    @ValueSource(strings = {
            "/",
            "/catalogo-personalizado",
            "/catalogo-basicos",
            "/catalogo-tazas",
            "/catalogo-disenos-listos",
            "/catalogo-general",
            "/carrito",
            "/editor",
            "/perfil",
            "/clave-temporal",
            "/admin"
    })
    @DisplayName("CA-05: Renderiza correctamente todas las vistas públicas y administrativas")
    void shouldRenderViewWithOkStatus_whenRouteIsRequested(String route) throws Exception {
        // ARRANGE
        var request = get(route);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }

    @ParameterizedTest(name = "M09-CA05: Vista {0} declara lang=\"es\" y viewport responsive")
    @ValueSource(strings = {
            "/",
            "/catalogo-personalizado",
            "/catalogo-basicos",
            "/catalogo-tazas",
            "/catalogo-disenos-listos",
            "/catalogo-general",
            "/carrito",
            "/editor",
            "/perfil",
            "/clave-temporal",
            "/admin"
    })
    @DisplayName("M09-CA05: Todas las rutas Thymeleaf incluyen lang=\"es\" y meta viewport")
    void shouldIncludeLangEsAndResponsiveViewport_whenRenderingPages(String route) throws Exception {
        // ARRANGE
        var request = get(route);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("lang=\"es\""),
                        containsString("name=\"viewport\"")
                )));
    }

    @ParameterizedTest(name = "CA-05/M09: Módulo JS {0} posee sintaxis JavaScript válida")
    @MethodSource("allStaticJavaScriptFiles")
    @DisplayName("Regresión JS Integral: Valida sintaxis de todos los módulos JS de tienda y panel")
    void shouldPassJavaScriptSyntaxCheck_whenStaticModuleIsValidated(String scriptRelativePath) throws Exception {
        // ARRANGE
        Path scriptPath = Path.of(scriptRelativePath);
        assertTrue(Files.exists(scriptPath), "No se encontró el script: " + scriptRelativePath);
        Assumptions.assumeTrue(isNodeAvailable(), "Node.js no está disponible en PATH para validar sintaxis JS");

        ProcessBuilder processBuilder = new ProcessBuilder("node", "--check", scriptPath.toString());
        processBuilder.redirectErrorStream(true);

        // ACT
        Process process = processBuilder.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();

        // ASSERT
        assertEquals(0, exitCode, "Error de sintaxis en " + scriptRelativePath + ":\n" + output);
    }

    static List<String> allStaticJavaScriptFiles() throws IOException {
        try (Stream<Path> stream = Files.walk(Path.of("src/main/resources/static/js"))) {
            List<String> files = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".js"))
                    .map(p -> p.toString().replace('\\', '/'))
                    .sorted()
                    .toList();
            assertTrue(files.size() >= 16, "Se esperaban al menos 16 módulos JS bajo static/js");
            return files;
        }
    }

    private boolean isNodeAvailable() {
        try {
            Process process = new ProcessBuilder("node", "--version").start();
            return process.waitFor() == 0;
        } catch (Exception ignored) {
            return false;
        }
    }
}
