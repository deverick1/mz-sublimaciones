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
import java.util.ArrayList;
import java.util.List;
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
 * Suite ATDD/TDD/AAA para Módulo M13: Accesibilidad táctil/teclado, responsive y regresión integral E2E v3.2.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EditorDisenoGelatoM13Test {

    private static final Path ESCALAS_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-escalas.js").toAbsolutePath();
    private static final Path FLUJO_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-flujo.js").toAbsolutePath();
    private static final Path CARRITO_ESTADO_JS_PATH = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath();
    private static final Path EDITOR_JS_PATH = Path.of("src/main/resources/static/js/editor-diseno.js").toAbsolutePath();
    private static final Path EDITOR_CSS_PATH = Path.of("src/main/resources/static/css/editor-diseno.css").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("M13-CA01: /editor expone lienzo enfocable, ayuda visible, live region y aria-describedby")
    void shouldRenderAccessibleCanvasStageInstructionsAndLiveRegion_whenEditorPageRequested() throws Exception {
        // ARRANGE
        var request = get("/editor");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"editorCanvasStage\""),
                        containsString("tabindex=\"0\""),
                        containsString("role=\"region\""),
                        containsString("aria-label=\"Lienzo interactivo de estampa\""),
                        containsString("aria-describedby=\"editorCanvasHelp\""),
                        containsString("id=\"editorCanvasHelp\""),
                        containsString("id=\"editorA11yStatus\""),
                        containsString("aria-live=\"polite\""),
                        containsString("aria-atomic=\"true\""),
                        containsString("aria-describedby=\"editorTarifaHint\""),
                        not(containsString("id=\"btnAjustar\""))
                )));
    }

    @ParameterizedTest(name = "M13-CA02: Flecha {0} (shift={1}) -> dx={2}, dy={3}")
    @CsvSource({
            "ArrowUp, false, 0, -2",
            "ArrowDown, false, 0, 2",
            "ArrowLeft, false, -2, 0",
            "ArrowRight, false, 2, 0",
            "ArrowUp, true, 0, -10",
            "ArrowDown, true, 0, 10",
            "ArrowLeft, true, -10, 0",
            "ArrowRight, true, 10, 0"
    })
    @DisplayName("M13-CA02: Calcula desplazamientos de teclado de 2px y 10px e ignora teclas no direccionales")
    void shouldComputeKeyboardNudgeDeltasForArrowKeys_whenFineOrCoarseStepRequested(
            String key,
            boolean shiftKey,
            int expectedDx,
            int expectedDy
    ) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir js/modulos/editor-escalas.js");
        String script = """
                const assert = require('assert');
                const EditorEscalas = require(process.argv[2]);
                assert.strictEqual(typeof EditorEscalas.calcularDesplazamientoTeclado, 'function',
                    'Debe exportar calcularDesplazamientoTeclado');

                const delta = EditorEscalas.calcularDesplazamientoTeclado('%s', %s);
                assert.deepStrictEqual(delta, { dx: %d, dy: %d });

                ['Enter', 'Tab', 'Escape', 'a'].forEach((ignoredKey) => {
                    assert.strictEqual(EditorEscalas.calcularDesplazamientoTeclado(ignoredKey, false), null);
                });
                """.formatted(key, shiftKey, expectedDx, expectedDy);

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, ESCALAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en calcularDesplazamientoTeclado: " + run.output());
    }

    @Test
    @DisplayName("M13-CA03: Retorna tiradores Fabric.js ampliados para punteros táctiles (pointer: coarse)")
    void shouldReturnEnlargedTouchControlsForCoarsePointer_whenConfiguringCanvasHandles() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir js/modulos/editor-escalas.js");
        String script = """
                const assert = require('assert');
                const EditorEscalas = require(process.argv[2]);
                assert.strictEqual(typeof EditorEscalas.obtenerConfigControlesCanvas, 'function',
                    'Debe exportar obtenerConfigControlesCanvas');

                const touchCfg = EditorEscalas.obtenerConfigControlesCanvas(true);
                const mouseCfg = EditorEscalas.obtenerConfigControlesCanvas(false);

                assert(touchCfg.cornerSize >= 16, 'cornerSize táctil debe ser >= 16');
                assert(touchCfg.touchCornerSize >= 32, 'touchCornerSize táctil debe ser >= 32');
                assert(touchCfg.padding >= 12, 'padding táctil debe ser >= 12');
                assert(touchCfg.rotatingPointOffset >= 40, 'rotatingPointOffset táctil debe ser >= 40');

                assert(mouseCfg.touchCornerSize >= 24, 'touchCornerSize escritorio debe ser >= 24');
                assert(touchCfg.cornerSize >= mouseCfg.cornerSize, 'táctil >= escritorio en cornerSize');
                assert(touchCfg.touchCornerSize >= mouseCfg.touchCornerSize, 'táctil >= escritorio en touchCornerSize');
                assert(touchCfg.padding >= mouseCfg.padding, 'táctil >= escritorio en padding');
                assert(touchCfg.rotatingPointOffset >= mouseCfg.rotatingPointOffset, 'táctil >= escritorio en rotatingPointOffset');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, ESCALAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en obtenerConfigControlesCanvas: " + run.output());
    }

    @Test
    @DisplayName("M13-CA05: Ejecuta pipeline E2E completo v3.2 desde borrador hasta incremento + y payload checkout")
    void shouldRunFullEndToEndGelatoPipelineFromDraftToCheckoutPayload_whenUserCustomizesAndStepsQuantity() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(ESCALAS_JS_PATH), "Debe existir editor-escalas.js");
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir editor-flujo.js");
        assertTrue(Files.exists(CARRITO_ESTADO_JS_PATH), "Debe existir carrito-estado.js");

        String script = """
                const assert = require('assert');
                const fs = require('fs');
                const vm = require('vm');

                const EditorEscalas = require(process.argv[2]);
                const EditorFlujo = require(process.argv[3]);
                const carritoEstadoSource = fs.readFileSync(process.argv[4], 'utf8');

                const draft = EditorFlujo.crearBorradorEditor({
                    productId: 42,
                    nombre: 'Remera Sublimada E2E',
                    cantidad: 2,
                    tecnica: 'SUBLIMACION',
                    tarifaEstampadoId: 1,
                    nombreEstampa: 'Logo bolsillo',
                    medidaCm: '8 x 8',
                    precio: 11000,
                    remera: true,
                    taza: false,
                    color: 'Blanco',
                    talle: 'L',
                    origenUrl: '/catalogo-personalizado'
                });

                const configZona = EditorEscalas.MOCKUPS_CONFIG.REMERA_FRENTE;
                const scaleFactor = EditorEscalas.MOCKUP_SCALE;
                const zonaPx = {
                    left: configZona.zona.x * scaleFactor,
                    top: configZona.zona.y * scaleFactor,
                    width: configZona.zona.w * scaleFactor,
                    height: configZona.zona.h * scaleFactor
                };

                const tarifaA4 = { id: 4, nombreEstampa: 'Hoja A4 completa', medidaCm: '21 x 29.7', precioTramo1: 16500 };
                const esc = EditorEscalas.calcularEscalaBloqueadaPorTarifa(2400, 3200, tarifaA4, configZona, scaleFactor);
                const optsBloqueo = EditorEscalas.crearOpcionesBloqueoEscala(esc.scaleLocked);
                assert.strictEqual(optsBloqueo.lockScalingX, true);
                assert.strictEqual(EditorEscalas.CONTROLES_SOLO_ROTACION.mtr, true);
                assert.strictEqual(EditorEscalas.CONTROLES_SOLO_ROTACION.br, false);

                let left = zonaPx.left + (zonaPx.width / 2);
                let top = zonaPx.top + (zonaPx.height / 2);
                const scaledW = 2400 * esc.scaleLocked;
                const scaledH = 3200 * esc.scaleLocked;

                for (let i = 0; i < 3; i++) {
                    const d = EditorEscalas.calcularDesplazamientoTeclado('ArrowRight', true);
                    left += d.dx;
                    top += d.dy;
                }
                for (let i = 0; i < 5; i++) {
                    const d = EditorEscalas.calcularDesplazamientoTeclado('ArrowUp', false);
                    left += d.dx;
                    top += d.dy;
                }

                const angulo = EditorEscalas.normalizarAngulo(270);
                assert.strictEqual(angulo, -90);

                const clamped = EditorEscalas.limitarPosicionEnZona(left, top, scaledW, scaledH, angulo, zonaPx);
                const dpi = EditorEscalas.calcularDpiFisico(2400, scaledW, zonaPx.width, configZona.cmAncho);
                assert(dpi > 0, 'DPI físico debe ser > 0');

                const geom = EditorFlujo.calcularGeometriaNormalizada({
                    left: clamped.left,
                    top: clamped.top,
                    scaledW,
                    scaledH,
                    angle: angulo,
                    zonaPx,
                    cmAncho: configZona.cmAncho,
                    cmAlto: configZona.cmAlto,
                    dpi
                });

                draft.tarifaEstampadoId = tarifaA4.id;
                draft.nombreEstampa = tarifaA4.nombreEstampa;
                draft.medidaCm = tarifaA4.medidaCm;
                draft.precio = tarifaA4.precioTramo1;

                const sideWorkspaces = {
                    FRENTE: {
                        archivoClave: 'private/disenos-clientes/e2e-logo.png',
                        archivoNombre: 'e2e-logo.png',
                        contentType: 'image/png',
                        tamanoBytes: 245000,
                        preview: 'data:image/jpeg;base64,PREVIEW_E2E',
                        transform: { left: clamped.left, top: clamped.top, scaleX: esc.scaleLocked, scaleY: esc.scaleLocked, angle: angulo },
                        geometria: geom,
                        dpi
                    },
                    ESPALDA: null
                };

                let cart = EditorFlujo.confirmarBorradorEnCarrito([], draft, sideWorkspaces, {
                    esRemera: true,
                    isEditMode: false
                });
                assert.strictEqual(cart.length, 1);
                assert.strictEqual(cart[0].unidades.length, 2);
                assert.strictEqual(cart[0].unidades[0].previewFrente, 'data:image/jpeg;base64,PREVIEW_E2E');
                assert.strictEqual(cart[0].unidades[1].previewFrente, undefined);

                cart[0].cantidad = 5;
                EditorFlujo.sincronizarUnidadesConDisenoCompartido(cart[0]);
                assert.strictEqual(cart[0].unidades.length, 5);
                for (let u = 1; u < 5; u++) {
                    assert.strictEqual(cart[0].unidades[u].archivoClaveFrente, 'private/disenos-clientes/e2e-logo.png');
                    assert.strictEqual(cart[0].unidades[u].previewFrente, undefined);
                    assert.strictEqual(cart[0].unidades[u].geometriaFrente.anguloGrados, -90);
                }

                const memStore = new Map();
                const sandbox = {
                    console,
                    EditorFlujo,
                    money: (n) => '$' + n,
                    localStorage: {
                        getItem: (k) => (memStore.has(k) ? memStore.get(k) : null),
                        setItem: (k, v) => memStore.set(k, String(v))
                    },
                    document: {
                        getElementById: () => null,
                        querySelectorAll: () => [],
                        addEventListener: () => {},
                        body: { classList: { contains: () => false } }
                    }
                };
                sandbox.window = sandbox;
                vm.runInNewContext(carritoEstadoSource, sandbox);

                const archivosCheckout = sandbox.window.mzCart.extraerArchivosV3Item(cart[0].unidades);
                assert.strictEqual(archivosCheckout.length, 1, 'Debe deduplicar unidades compartidas en 1 archivo');
                assert.strictEqual(archivosCheckout[0].cara, 'FRENTE');
                assert.strictEqual(archivosCheckout[0].storageKey, 'private/disenos-clientes/e2e-logo.png');
                assert.strictEqual(archivosCheckout[0].contentType, 'image/png');
                assert.strictEqual(archivosCheckout[0].tamanoBytes, 245000);
                assert.strictEqual(archivosCheckout[0].anguloGrados, -90);
                assert(archivosCheckout[0].posXPct >= 0 && archivosCheckout[0].posXPct <= 100);
                assert(archivosCheckout[0].posYPct >= 0 && archivosCheckout[0].posYPct <= 100);
                assert(archivosCheckout[0].anchoCm > 0 && archivosCheckout[0].altoCm > 0);
                assert.strictEqual(archivosCheckout[0].dpiCalculado, dpi);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(
                script,
                ESCALAS_JS_PATH.toString(),
                FLUJO_JS_PATH.toString(),
                CARRITO_ESTADO_JS_PATH.toString()
        );

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en pipeline E2E v3.2: " + run.output());
    }

    @Test
    @DisplayName("M13-CA02/CA03/CA04: Verifica contratos de ergonomía táctil, teclado y responsive CSS en editor-diseno.js/css")
    void shouldWireTouchErgonomicsKeyboardNudgeAndResponsiveCss_whenStaticContractsChecked() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH), "Debe existir editor-diseno.js");
        assertTrue(Files.exists(EDITOR_CSS_PATH), "Debe existir editor-diseno.css");

        // ACT
        String editorJs = Files.readString(EDITOR_JS_PATH);
        String editorCss = Files.readString(EDITOR_CSS_PATH);

        // ASSERT — JS contracts
        assertTrue(editorJs.contains("editorCanvasStage"), "editor-diseno.js debe enlazar #editorCanvasStage");
        assertTrue(editorJs.contains("calcularDesplazamientoTeclado"), "editor-diseno.js debe usar calcularDesplazamientoTeclado");
        assertTrue(editorJs.contains("obtenerConfigControlesCanvas"), "editor-diseno.js debe usar obtenerConfigControlesCanvas");
        assertTrue(editorJs.contains("touchCornerSize"), "editor-diseno.js debe configurar touchCornerSize");
        assertTrue(editorJs.contains("editorA11yStatus"), "editor-diseno.js debe actualizar #editorA11yStatus");
        assertTrue(editorJs.contains("keydown"), "editor-diseno.js debe registrar eventos keydown");
        assertTrue(editorJs.contains("ArrowLeft"), "editor-diseno.js debe soportar navegación ArrowLeft en pestañas");
        assertTrue(editorJs.contains("ArrowRight"), "editor-diseno.js debe soportar navegación ArrowRight en pestañas");

        // ASSERT — CSS contracts
        assertTrue(editorCss.contains("touch-action: none"), "editor-diseno.css debe aislar gestos táctiles en el lienzo");
        assertTrue(editorCss.contains("@media (pointer: coarse)"), "editor-diseno.css debe definir reglas para pointer: coarse");
        assertTrue(editorCss.contains("@container editor-sidebar"), "editor-diseno.css debe incluir container query de sidebar");
        assertTrue(editorCss.contains(".visually-hidden"), "editor-diseno.css debe incluir utilidad .visually-hidden");
        assertTrue(editorCss.contains("env(safe-area-inset-bottom"), "editor-diseno.css debe respetar safe-area-inset-bottom");
        assertTrue(editorCss.contains("#editorCanvasStage:focus-visible"), "editor-diseno.css debe estilizar #editorCanvasStage:focus-visible");

        Matcher mobileBlock = Pattern.compile("@media\\s*\\(max-width:\\s*767px\\)\\s*\\{.*?body\\.editor-page\\s*\\{([^}]*)}", Pattern.DOTALL)
                .matcher(editorCss);
        assertTrue(mobileBlock.find(), "Debe existir regla móvil para body.editor-page");
        assertFalse(mobileBlock.group(1).contains("overflow-x: hidden"),
                "body.editor-page móvil no debe usar overflow-x: hidden para ocultar desbordes");
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String... args) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-m13-node-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            List<String> command = new ArrayList<>();
            command.add("node");
            command.add(tempScript.toString());
            command.addAll(List.of(args));
            ProcessBuilder pb = new ProcessBuilder(command);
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
