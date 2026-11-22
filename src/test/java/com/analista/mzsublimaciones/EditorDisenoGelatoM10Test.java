package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
 * Suite ATDD/TDD/AAA para Módulo M10: Motor Canvas Gelato, escalas bloqueadas por tarifa y rotación.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EditorDisenoGelatoM10Test {

    private static final Path ESCALAS_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-escalas.js").toAbsolutePath();
    private static final Path EDITOR_JS_PATH = Path.of("src/main/resources/static/js/editor-diseno.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("M10-CA01/CA03/CA05: /editor renderiza selector de estampa y rotación sin #btnAjustar")
    void shouldRenderGelatoControlsWithoutManualAdjustButton_whenEditorPageRequested() throws Exception {
        // ARRANGE
        var request = get("/editor");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"editorTarifaSelect\""),
                        containsString("id=\"editorDimensionesFisicasBadge\""),
                        containsString("id=\"btnRotarIzq\""),
                        containsString("id=\"btnRotarDer\""),
                        containsString("id=\"btnResetRotacion\""),
                        containsString("id=\"inputAnguloRotacion\""),
                        containsString("id=\"editorAnguloValor\""),
                        containsString("js/modulos/editor-escalas.js"),
                        not(containsString("id=\"btnAjustar\""))
                )));
    }

    @ParameterizedTest(name = "M10-CA02: Parseo de medidaCm \"{0}\" en área {1}x{2} cm -> {3}x{4} cm")
    @CsvSource({
            "'8 x 8', 30, 40, 8, 8",
            "'10 x 10', 30, 40, 10, 10",
            "'21 x 14.8', 30, 40, 21, 14.8",
            "'21 x 29.7', 30, 40, 21, 29.7",
            "'2 hojas A4', 30, 40, 21, 29.7",
            "'21 x 30', 30, 40, 21, 30",
            "'28 x 35', 30, 40, 28, 35",
            "'40 x 50', 30, 40, 30, 40",
            "'1m completo', 30, 40, 30, 40",
            "'', 30, 40, 10, 10",
            "'28 x 35', 20, 9.5, 20, 9.5"
    })
    @DisplayName("M10-CA02: Parsea las 10 tarifas oficiales y acota dimensiones al área imprimible")
    void shouldParseMedidaCmAndClampToPrintableArea_whenOfficialTarifaProvided(
            String medidaCm,
            double areaW,
            double areaH,
            double expectedW,
            double expectedH
    ) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir js/modulos/editor-escalas.js");
        String escapedMedida = medidaCm.replace("\\", "\\\\").replace("'", "\\'");
        String script = """
                const assert = require('assert');
                const EditorEscalas = require(process.argv[2]);
                const res = EditorEscalas.parsearMedidaCm('%s', %s, %s);
                assert.strictEqual(res.anchoCm, %s);
                assert.strictEqual(res.altoCm, %s);
                """.formatted(escapedMedida, areaW, areaH, expectedW, expectedH);

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, ESCALAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al evaluar parsearMedidaCm: " + run.output());
    }

    @Test
    @DisplayName("M10-CA02/CA03: Calcula escala proporcional bloqueada por tarifa y oculta tiradores de escala")
    void shouldComputeProportionalLockedScaleAndHideResizeHandles_whenImageLoadedForDifferentTarifas() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir js/modulos/editor-escalas.js");
        String script = """
                const assert = require('assert');
                const EditorEscalas = require(process.argv[2]);
                const config = EditorEscalas.MOCKUPS_CONFIG.REMERA_FRENTE;
                const imgW = 2000;
                const imgH = 1000;

                const res8 = EditorEscalas.calcularEscalaBloqueadaPorTarifa(imgW, imgH, { medidaCm: '8 x 8' }, config);
                const res10 = EditorEscalas.calcularEscalaBloqueadaPorTarifa(imgW, imgH, { medidaCm: '10 x 10' }, config);
                const resA4 = EditorEscalas.calcularEscalaBloqueadaPorTarifa(imgW, imgH, { medidaCm: '21 x 29.7' }, config);

                assert(res8.scaleLocked > 0, 'scaleLocked debe ser positiva');
                assert(res8.scaleLocked < res10.scaleLocked, '8x8 debe escalar menor que 10x10');
                assert(res10.scaleLocked < resA4.scaleLocked, '10x10 debe escalar menor que A4');
                assert(Math.abs((imgW * resA4.scaleLocked) / (imgH * resA4.scaleLocked) - 2.0) < 1e-6, 'Debe preservar aspect ratio');

                const opts = EditorEscalas.crearOpcionesBloqueoEscala(res8.scaleLocked);
                assert.strictEqual(opts.scaleX, res8.scaleLocked);
                assert.strictEqual(opts.scaleY, res8.scaleLocked);
                assert.strictEqual(opts.lockScalingX, true);
                assert.strictEqual(opts.lockScalingY, true);
                assert.strictEqual(opts.lockUniScaling, true);
                assert.strictEqual(opts.lockSkewingX, true);
                assert.strictEqual(opts.lockSkewingY, true);
                assert.strictEqual(opts.lockScalingFlip, true);

                const ctrls = EditorEscalas.CONTROLES_SOLO_ROTACION;
                ['tl', 'tr', 'bl', 'br', 'ml', 'mr', 'mt', 'mb'].forEach(k => {
                    assert.strictEqual(ctrls[k], false, 'Tirador ' + k + ' debe estar oculto');
                });
                assert.strictEqual(ctrls.mtr, true, 'Tirador superior de rotación mtr debe permanecer visible');

                assert.strictEqual(EditorEscalas.isDobleCaraTarifa({ nombreEstampa: 'Frente + espalda' }), true);
                assert.strictEqual(EditorEscalas.isDobleCaraTarifa({ nombreEstampa: 'Hoja A4 completa' }), false);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, ESCALAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al evaluar escala bloqueada y tiradores: " + run.output());
    }

    @Test
    @DisplayName("M10-CA04/CA05: Acota posición dentro del área imprimible y normaliza ángulos en [-180, 180]")
    void shouldClampPositionInsidePrintableZoneAndNormalizeAngles_whenMovingOrRotating() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir js/modulos/editor-escalas.js");
        String script = """
                const assert = require('assert');
                const EditorEscalas = require(process.argv[2]);
                const zonaPx = { left: 100, top: 80, width: 200, height: 240 };

                const outLeftTop = EditorEscalas.limitarPosicionEnZona(50, 40, 80, 60, 0, zonaPx);
                assert.strictEqual(outLeftTop.left, 140);
                assert.strictEqual(outLeftTop.top, 110);

                const outRightBottom = EditorEscalas.limitarPosicionEnZona(400, 400, 80, 60, 0, zonaPx);
                assert.strictEqual(outRightBottom.left, 260);
                assert.strictEqual(outRightBottom.top, 290);

                const inside = EditorEscalas.limitarPosicionEnZona(200, 180, 80, 60, 0, zonaPx);
                assert.strictEqual(inside.left, 200);
                assert.strictEqual(inside.top, 180);

                const rotated90 = EditorEscalas.limitarPosicionEnZona(100, 80, 80, 40, 90, zonaPx);
                assert.strictEqual(Math.round(rotated90.left), 120);
                assert.strictEqual(Math.round(rotated90.top), 120);

                assert.strictEqual(EditorEscalas.normalizarAngulo(-270), 90);
                assert.strictEqual(EditorEscalas.normalizarAngulo(270), -90);
                assert.strictEqual(EditorEscalas.normalizarAngulo(360), 0);
                assert.strictEqual(EditorEscalas.normalizarAngulo(-180), -180);
                assert.strictEqual(EditorEscalas.normalizarAngulo(180), 180);
                assert.strictEqual(EditorEscalas.normalizarAngulo(450), 90);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, ESCALAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al evaluar clamping y rotación: " + run.output());
    }

    @Test
    @DisplayName("M10-CA06: Calcula DPI físico real y clasifica calidad en baja, buena o excelente")
    void shouldCalculatePhysicalDpiAndClassifyQuality_whenDimensionsKnown() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir js/modulos/editor-escalas.js");
        String script = """
                const assert = require('assert');
                const EditorEscalas = require(process.argv[2]);

                const dpiLow = EditorEscalas.calcularDpiFisico(400, 200, 200, 30);
                const dpiGood = EditorEscalas.calcularDpiFisico(1800, 200, 200, 30);
                const dpiExc = EditorEscalas.calcularDpiFisico(3000, 140, 200, 30);

                assert(dpiLow < 120, 'DPI bajo esperado: ' + dpiLow);
                assert(dpiGood >= 120 && dpiGood < 250, 'DPI bueno esperado: ' + dpiGood);
                assert(dpiExc >= 250, 'DPI excelente esperado: ' + dpiExc);

                assert.strictEqual(EditorEscalas.clasificarCalidadDpi(dpiLow).clase, 'baja');
                assert.strictEqual(EditorEscalas.clasificarCalidadDpi(dpiGood).clase, 'buena');
                assert.strictEqual(EditorEscalas.clasificarCalidadDpi(dpiExc).clase, 'excelente');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, ESCALAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al evaluar cálculo de DPI: " + run.output());
    }

    @Test
    @DisplayName("M10-CA01/CA03/CA06: editor-diseno.js enlaza /api/publico/tarifas, EditorEscalas y storageKey sin btnAjustar")
    void shouldReferenceTarifasEndpointAndLockScalingInEditorScript_whenStaticContractChecked() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH), "Debe existir js/editor-diseno.js");

        // ACT
        String editorJsContent = Files.readString(EDITOR_JS_PATH);

        // ASSERT
        assertTrue(editorJsContent.contains("/api/publico/tarifas"), "Debe consumir GET /api/publico/tarifas");
        assertTrue(editorJsContent.contains("EditorEscalas"), "Debe delegar cálculos en EditorEscalas");
        assertTrue(editorJsContent.contains("CONTROLES_SOLO_ROTACION"), "Debe aplicar CONTROLES_SOLO_ROTACION");
        assertTrue(editorJsContent.contains("limitarPosicionEnZona"), "Debe acotar movimiento dentro de la zona imprimible");
        assertTrue(editorJsContent.contains("storageKey"), "Debe soportar respuesta storageKey del upload M03");
        assertFalse(editorJsContent.contains("btnAjustar"), "No debe existir referencia alguna a #btnAjustar");
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String moduleArg) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-m10-node-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            ProcessBuilder pb = new ProcessBuilder("node", tempScript.toString(), moduleArg);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            return new NodeRunResult(exitCode, output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
