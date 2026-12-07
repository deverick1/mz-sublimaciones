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
 * Suite ATDD/TDD/AAA para Módulo M11: Flujo Catálogo -> Editor Gelato -> Catálogo / Carrito y cantidades +/-.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EditorDisenoGelatoM11Test {

    private static final Path FLUJO_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-flujo.js").toAbsolutePath();
    private static final Path DETALLE_JS_PATH = Path.of("src/main/resources/static/js/modulos/detalle-producto.js").toAbsolutePath();
    private static final Path EDITOR_JS_PATH = Path.of("src/main/resources/static/js/editor-diseno.js").toAbsolutePath();
    private static final Path EDITOR_CSS_PATH = Path.of("src/main/resources/static/css/editor-diseno.css").toAbsolutePath();
    private static final Path CARRITO_JS_PATH = Path.of("src/main/resources/static/js/carrito.js").toAbsolutePath();
    private static final Path CARRITO_ESTADO_JS_PATH = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("M11-CA03: /editor renderiza botones duales de guardado, región de estado y editor-flujo.js")
    void shouldRenderDualExitSaveButtonsAndStatusRegion_whenEditorPageRequested() throws Exception {
        // ARRANGE
        var request = get("/editor");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"btnGuardarEIrAlCarrito\""),
                        containsString("id=\"btnGuardarYSeguir\""),
                        containsString("id=\"editorStatusMsg\""),
                        containsString("id=\"editorProductPriceBreakdown\""),
                        containsString("class=\"editor-price-breakdown\""),
                        containsString("js/modulos/editor-flujo.js")
                )));
    }

    @Test
    @DisplayName("M11-CA01/CA06: /catalogo-personalizado renderiza modal simplificado (técnica, color, talle) y /carrito enlaces de retorno")
    void shouldRenderSimplifiedGarmentModalAndCatalogNavigationLinks_whenCatalogAndCartRequested() throws Exception {
        // ARRANGE
        var catalogoReq = get("/catalogo-personalizado");
        var carritoReq = get("/carrito");

        // ACT
        ResultActions catalogoRes = mockMvc.perform(catalogoReq);
        ResultActions carritoRes = mockMvc.perform(carritoReq);

        // ASSERT
        catalogoRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"productTecnica\""),
                        containsString("id=\"productColor\""),
                        containsString("id=\"productTalle\""),
                        containsString("js/modulos/editor-flujo.js"),
                        not(containsString("id=\"productTarifa\"")),
                        not(containsString("id=\"productConfigArchivos\"")),
                        not(containsString("id=\"productFileUnica\"")),
                        not(containsString("id=\"productCantidad\"")),
                        not(containsString("id=\"productNotas\""))
                )));

        carritoRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("js/modulos/editor-flujo.js"),
                        containsString("href=\"/catalogo-personalizado\""),
                        containsString("href=\"/catalogo-general\"")
                )));
    }

    @Test
    @DisplayName("M11-CA01/CA03: Confirma borrador en carrito y actualiza in-place al re-editar sin duplicar")
    void shouldCommitDraftIntoCartAndUpdateInPlaceOnReEdit_whenSavingFromEditor() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir js/modulos/editor-flujo.js");
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[2]);

                const draft = EditorFlujo.crearBorradorEditor({
                    productId: 10,
                    nombre: 'Remera Sublimada',
                    cantidad: 2,
                    tecnica: 'SUBLIMACION',
                    tarifaEstampadoId: 1,
                    nombreEstampa: 'Logo bolsillo',
                    medidaCm: '8 x 8',
                    precio: 11000,
                    remera: true,
                    taza: false,
                    color: 'Blanco',
                    talle: 'M',
                    origenUrl: '/catalogo-personalizado'
                });

                assert(draft.cartItemId, 'Draft debe tener cartItemId');
                assert.strictEqual(draft.cantidad, 2);
                assert.strictEqual(draft.origenUrl, '/catalogo-personalizado');
                assert.strictEqual(draft.unidades.length, 2);

                const sideWorkspaces = {
                    FRENTE: {
                        archivoClave: 'private/disenos-clientes/frente.png',
                        archivoNombre: 'frente.png',
                        contentType: 'image/png',
                        tamanoBytes: 12000,
                        preview: 'data:image/jpeg;base64,AAA',
                        transform: { left: 250, top: 240, scaleX: 0.1, scaleY: 0.1, angle: 0 },
                        geometria: { posXPct: 50, posYPct: 50, anguloGrados: 0, anchoCm: 8, altoCm: 8, dpiCalculado: 300 },
                        dpi: 300
                    },
                    ESPALDA: null
                };

                const cart1 = EditorFlujo.confirmarBorradorEnCarrito([], draft, sideWorkspaces, {
                    esRemera: true,
                    isEditMode: false
                });

                assert.strictEqual(cart1.length, 1);
                assert.strictEqual(cart1[0].unidades.length, 2);
                assert.strictEqual(cart1[0].unidades[0].archivoClaveFrente, 'private/disenos-clientes/frente.png');
                assert.strictEqual(cart1[0].unidades[0].previewFrente, 'data:image/jpeg;base64,AAA');
                assert.strictEqual(cart1[0].unidades[0].geometriaFrente.posXPct, 50);
                assert.strictEqual(cart1[0].unidades[1].archivoClaveFrente, 'private/disenos-clientes/frente.png');
                assert.strictEqual(cart1[0].unidades[1].previewFrente, undefined);

                const updatedWorkspaces = {
                    FRENTE: {
                        archivoClave: 'private/disenos-clientes/frente-v2.png',
                        archivoNombre: 'frente-v2.png',
                        contentType: 'image/png',
                        tamanoBytes: 15000,
                        preview: 'data:image/jpeg;base64,BBB',
                        transform: { left: 260, top: 245, scaleX: 0.1, scaleY: 0.1, angle: 15 },
                        geometria: { posXPct: 55, posYPct: 52, anguloGrados: 15, anchoCm: 8, altoCm: 8, dpiCalculado: 300 },
                        dpi: 300
                    },
                    ESPALDA: null
                };

                const cart2 = EditorFlujo.confirmarBorradorEnCarrito(cart1, cart1[0], updatedWorkspaces, {
                    esRemera: true,
                    isEditMode: true
                });

                assert.strictEqual(cart2.length, 1, 'Re-edición no debe duplicar el ítem en el carrito');
                assert.strictEqual(cart2[0].unidades[0].archivoClaveFrente, 'private/disenos-clientes/frente-v2.png');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, FLUJO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al evaluar flujo borrador -> carrito: " + run.output());
    }

    @ParameterizedTest(name = "M11-CA02: Validación esRemera={0}, dosCaras={1}, frente={2}, espalda={3} -> valido={4}")
    @CsvSource({
            "true, false, true, false, true, ''",
            "true, false, false, true, true, ''",
            "true, false, false, false, false, 'FRENTE'",
            "true, true, true, true, true, ''",
            "true, true, true, false, false, 'ESPALDA'",
            "true, true, false, true, false, 'FRENTE'",
            "false, false, true, false, true, ''",
            "false, false, false, false, false, 'FRENTE'"
    })
    @DisplayName("M11-CA02: Valida diseños obligatorios de 1 o 2 caras antes de guardar en carrito")
    void shouldValidateSingleAndDoubleSideRequirements_whenSavingDesign(
            boolean esRemera,
            boolean requiereDosCaras,
            boolean hasFrente,
            boolean hasEspalda,
            boolean expectedValid,
            String expectedMissingSide
    ) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir js/modulos/editor-flujo.js");
        String missingExpr = expectedMissingSide == null || expectedMissingSide.isEmpty() ? "null" : "'" + expectedMissingSide + "'";
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[2]);
                const sideWorkspaces = {
                    FRENTE: %s ? { archivoClave: 'private/disenos-clientes/f.png' } : null,
                    ESPALDA: %s ? { archivoClave: 'private/disenos-clientes/e.png' } : null
                };
                const res = EditorFlujo.validarDisenoParaGuardar({
                    esRemera: %s,
                    requiereDosCaras: %s,
                    sideWorkspaces
                });
                assert.strictEqual(res.valido, %s);
                assert.strictEqual(res.caraFaltante, %s);
                """.formatted(hasFrente, hasEspalda, esRemera, requiereDosCaras, expectedValid, missingExpr);

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, FLUJO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al validar caras obligatorias: " + run.output());
    }

    @Test
    @DisplayName("M11-CA05: Sincroniza diseño compartido al aumentar o reducir cantidad sin clonar previews Base64")
    void shouldCloneSharedDesignAcrossUnitsWithoutPreviewBloat_whenQuantityChanges() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir js/modulos/editor-flujo.js");
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[2]);

                const item = {
                    cartItemId: 'remera-1',
                    cantidad: 4,
                    unidades: [{
                        archivoClaveFrente: 'private/disenos-clientes/frente.png',
                        archivoNombreFrente: 'frente.png',
                        archivoClaveEspalda: 'private/disenos-clientes/espalda.png',
                        archivoNombreEspalda: 'espalda.png',
                        previewFrente: 'data:image/jpeg;base64,HEAVY_F',
                        previewEspalda: 'data:image/jpeg;base64,HEAVY_E',
                        geometriaFrente: { posXPct: 50, posYPct: 45, anguloGrados: 0, anchoCm: 21, altoCm: 29.7, dpiCalculado: 280 },
                        dpiFrente: 280
                    }]
                };

                EditorFlujo.sincronizarUnidadesConDisenoCompartido(item);
                assert.strictEqual(item.unidades.length, 4);
                assert.strictEqual(item.unidades[0].previewFrente, 'data:image/jpeg;base64,HEAVY_F');
                for (let idx = 1; idx < 4; idx++) {
                    assert.strictEqual(item.unidades[idx].archivoClaveFrente, 'private/disenos-clientes/frente.png');
                    assert.strictEqual(item.unidades[idx].archivoClaveEspalda, 'private/disenos-clientes/espalda.png');
                    assert.strictEqual(item.unidades[idx].geometriaFrente.posXPct, 50);
                    assert.strictEqual(item.unidades[idx].dpiFrente, 280);
                    assert.strictEqual(item.unidades[idx].previewFrente, undefined);
                    assert.strictEqual(item.unidades[idx].previewEspalda, undefined);
                }

                item.cantidad = 2;
                EditorFlujo.sincronizarUnidadesConDisenoCompartido(item);
                assert.strictEqual(item.unidades.length, 2);
                assert.strictEqual(item.unidades[0].previewFrente, 'data:image/jpeg;base64,HEAVY_F');
                assert.strictEqual(item.unidades[1].archivoClaveFrente, 'private/disenos-clientes/frente.png');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, FLUJO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al clonar diseño compartido por cantidad: " + run.output());
    }

    @Test
    @DisplayName("M11-CA04: Calcula geometría normalizada en porcentajes [0..100], ángulo [-180..180] y centímetros reales")
    void shouldComputeNormalizedGeometryWithinZeroToHundredPercent_whenCalculatingPrintCoordinates() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir js/modulos/editor-flujo.js");
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[2]);

                const geom = EditorFlujo.calcularGeometriaNormalizada({
                    left: 200,
                    top: 200,
                    scaledW: 100,
                    scaledH: 120,
                    angle: 270,
                    zonaPx: { left: 100, top: 80, width: 200, height: 240 },
                    cmAncho: 30,
                    cmAlto: 40,
                    dpi: 300
                });

                assert.strictEqual(geom.posXPct, 50);
                assert.strictEqual(geom.posYPct, 50);
                assert.strictEqual(geom.anguloGrados, -90);
                assert.strictEqual(geom.anchoCm, 15);
                assert.strictEqual(geom.altoCm, 20);
                assert.strictEqual(geom.dpiCalculado, 300);

                const clamped = EditorFlujo.calcularGeometriaNormalizada({
                    left: -50,
                    top: 999,
                    scaledW: 50,
                    scaledH: 60,
                    angle: 360,
                    zonaPx: { left: 100, top: 80, width: 200, height: 240 },
                    cmAncho: 30,
                    cmAlto: 40,
                    dpi: 180
                });
                assert.strictEqual(clamped.posXPct, 0);
                assert.strictEqual(clamped.posYPct, 100);
                assert.strictEqual(clamped.anguloGrados, 0);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, FLUJO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al calcular geometría normalizada: " + run.output());
    }

    @Test
    @DisplayName("Desglose precio editor: calcula base + diseño según tarifa igual para tazas y remeras")
    void shouldComputeProductAndTariffPriceBreakdownForMugAndShirt_whenEditorFlujoEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir js/modulos/editor-flujo.js");
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[2]);
                assert.strictEqual(typeof EditorFlujo.calcularDesglosePrecioEditor, 'function');

                const desgloseTaza = EditorFlujo.calcularDesglosePrecioEditor(
                    {
                        nombre: 'taza',
                        categoriaComercial: 'TAZA',
                        taza: true,
                        remera: false,
                        precioBase: 8000,
                        precio: 10000
                    },
                    {
                        id: 11,
                        nombreEstampa: 'Envolvente',
                        medidaCm: '20 x 9.5',
                        precioTramo1: 2000
                    }
                );
                assert.strictEqual(desgloseTaza.precioBase, 8000);
                assert.strictEqual(desgloseTaza.precioDiseno, 2000);
                assert.strictEqual(desgloseTaza.precioTotal, 10000);
                assert.strictEqual(desgloseTaza.tieneDesglose, true);
                assert.strictEqual(desgloseTaza.etiquetaBase, 'Precio de la taza');
                assert.strictEqual(desgloseTaza.etiquetaDiseno, 'Diseño (Envolvente)');

                const desgloseRemera = EditorFlujo.calcularDesglosePrecioEditor(
                    {
                        nombre: 'Remera Manga corta Lisa',
                        categoriaComercial: 'TEXTIL',
                        remera: true,
                        taza: false,
                        precioBase: 12000,
                        precio: 12900
                    },
                    {
                        id: 1,
                        nombreEstampa: 'Logo bolsillo',
                        medidaCm: '8 x 8',
                        precioTramo1: 900
                    }
                );
                assert.strictEqual(desgloseRemera.precioBase, 12000);
                assert.strictEqual(desgloseRemera.precioDiseno, 900);
                assert.strictEqual(desgloseRemera.precioTotal, 12900);
                assert.strictEqual(desgloseRemera.tieneDesglose, true);
                assert.strictEqual(desgloseRemera.etiquetaBase, 'Precio de la prenda');
                assert.strictEqual(desgloseRemera.etiquetaDiseno, 'Diseño (Logo bolsillo)');

                const desgloseSinTarifa = EditorFlujo.calcularDesglosePrecioEditor(
                    {
                        nombre: 'taza',
                        categoriaComercial: 'TAZA',
                        taza: true,
                        precioBase: 8000
                    },
                    null
                );
                assert.strictEqual(desgloseSinTarifa.precioBase, 8000);
                assert.strictEqual(desgloseSinTarifa.precioDiseno, 0);
                assert.strictEqual(desgloseSinTarifa.precioTotal, 8000);
                assert.strictEqual(desgloseSinTarifa.tieneDesglose, false);

                const desglosePrueba = EditorFlujo.calcularDesglosePrecioEditor(
                    {
                        nombre: 'Remera (Modo Prueba)'
                    },
                    {
                        nombreEstampa: 'Logo bolsillo',
                        precioTramo1: 900
                    }
                );
                assert.strictEqual(desglosePrueba.precioBase, 0);
                assert.strictEqual(desglosePrueba.precioDiseno, 900);
                assert.strictEqual(desglosePrueba.precioTotal, 900);
                assert.strictEqual(desglosePrueba.tieneDesglose, false);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, FLUJO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al evaluar desglose de precio del editor: " + run.output());
    }

    @Test
    @DisplayName("M11-CA01..CA06: Contratos de integración en detalle-producto.js, editor-diseno.js, carrito-estado.js y carrito.js")
    void shouldWireDraftSessionDualExitAndSharedQuantityInScripts_whenStaticContractsChecked() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(DETALLE_JS_PATH));
        assertTrue(Files.exists(EDITOR_JS_PATH));
        assertTrue(Files.exists(EDITOR_CSS_PATH));
        assertTrue(Files.exists(CARRITO_JS_PATH));
        assertTrue(Files.exists(CARRITO_ESTADO_JS_PATH));

        // ACT
        String detalleJs = Files.readString(DETALLE_JS_PATH);
        String editorJs = Files.readString(EDITOR_JS_PATH);
        String editorCss = Files.readString(EDITOR_CSS_PATH);
        String carritoJs = Files.readString(CARRITO_JS_PATH);
        String carritoEstadoJs = Files.readString(CARRITO_ESTADO_JS_PATH);

        // ASSERT
        assertTrue(detalleJs.contains("mz_editor_draft"), "detalle-producto.js debe persistir borrador mz_editor_draft");
        assertTrue(detalleJs.contains("/editor?mode=draft"), "detalle-producto.js debe navegar a /editor?mode=draft");
        assertTrue(detalleJs.contains("productTecnica"), "detalle-producto.js debe leer #productTecnica");
        assertTrue(detalleJs.contains("productColor"), "detalle-producto.js debe leer #productColor");
        assertTrue(detalleJs.contains("productTalle"), "detalle-producto.js debe leer #productTalle");
        assertFalse(detalleJs.contains("productTarifa"), "detalle-producto.js no debe pedir tarifa en el modal");
        assertFalse(detalleJs.contains("productFileUnica"), "detalle-producto.js no debe pedir archivos en el modal");
        assertFalse(detalleJs.contains("productCantidad"), "detalle-producto.js no debe pedir cantidad en el modal");
        assertFalse(detalleJs.contains("productNotas"), "detalle-producto.js no debe pedir notas en el modal");

        assertTrue(editorJs.contains("btnGuardarEIrAlCarrito"), "editor-diseno.js debe enlazar #btnGuardarEIrAlCarrito");
        assertTrue(editorJs.contains("btnGuardarYSeguir"), "editor-diseno.js debe enlazar #btnGuardarYSeguir");
        assertTrue(editorJs.contains("mz_editor_draft"), "editor-diseno.js debe consumir/limpiar mz_editor_draft");
        assertTrue(editorJs.contains("/api/publico/disenos/upload-doble-cara"), "editor-diseno.js debe soportar upload doble cara");
        assertTrue(editorJs.contains("EditorFlujo"), "editor-diseno.js debe delegar en EditorFlujo");
        assertTrue(editorJs.contains("editorProductPriceBreakdown"), "editor-diseno.js debe actualizar #editorProductPriceBreakdown");
        assertTrue(editorJs.contains("calcularDesglosePrecioEditor"), "editor-diseno.js debe calcular desglose con calcularDesglosePrecioEditor");
        assertTrue(editorJs.contains("renderResumenPrecioEditor"), "editor-diseno.js debe renderizar resumen y desglose de precio");
        assertFalse(editorJs.contains("productPriceEl.textContent = formatPrecio(currentTarifa.precioTramo1)"),
                "editor-diseno.js no debe sobrescribir el precio total solo con la tarifa");

        assertTrue(editorCss.contains(".editor-price-breakdown"), "editor-diseno.css debe estilizar .editor-price-breakdown");
        assertTrue(editorCss.contains(".editor-price-breakdown[hidden]"), "editor-diseno.css debe respetar atributo hidden");
        assertTrue(editorCss.contains("tabular-nums"), "editor-diseno.css debe alinear cifras con tabular-nums");

        assertTrue(carritoJs.contains("sincronizarUnidadesConDisenoCompartido"), "carrito.js debe sincronizar diseño compartido al ajustar cantidad");
        assertTrue(carritoJs.contains("medidaCm"), "carrito.js debe mostrar la medida de estampa");
        assertTrue(carritoEstadoJs.contains("sincronizarUnidadesConDisenoCompartido"), "carrito-estado.js debe sincronizar diseño compartido");
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String moduleArg) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-m11-node-", ".cjs");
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
