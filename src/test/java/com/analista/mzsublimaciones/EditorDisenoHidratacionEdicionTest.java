package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Suite ATDD/TDD/AAA para la hidratación y conservación de imagen al editar diseños desde el carrito.
 */
class EditorDisenoHidratacionEdicionTest {

    private static final Path ESCALAS_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-escalas.js").toAbsolutePath();
    private static final Path FLUJO_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-flujo.js").toAbsolutePath();
    private static final Path UTILIDADES_JS_PATH = Path.of("src/main/resources/static/js/core/utilidades.js").toAbsolutePath();
    private static final Path EDITOR_JS_PATH = Path.of("src/main/resources/static/js/editor-diseno.js").toAbsolutePath();
    private static final Path CARRITO_JS_PATH = Path.of("src/main/resources/static/js/carrito.js").toAbsolutePath();

    @Test
    @DisplayName("Serialización: EditorFlujo y saveCartToStorage persisten y conservan disenoUrl en cara única y doble cara")
    void shouldPersistAndPreserveDisenoUrlAcrossSingleAndDoubleFaceEdits_whenConfirmingCartWithoutReupload() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir editor-flujo.js");
        assertTrue(Files.exists(UTILIDADES_JS_PATH), "Debe existir utilidades.js");

        String script = """
                const assert = require('assert');
                const fs = require('fs');
                const vm = require('vm');
                const EditorFlujo = require(process.argv[2]);
                const utilidadesSrc = fs.readFileSync(process.argv[3], 'utf8');

                const store = new Map();
                const sandbox = {
                  console,
                  localStorage: {
                    getItem: (k) => (store.has(k) ? store.get(k) : null),
                    setItem: (k, v) => store.set(k, String(v))
                  },
                  document: { getElementById: () => null }
                };
                sandbox.window = sandbox;
                vm.runInNewContext(utilidadesSrc, sandbox);

                // 1) Taza (cara única)
                const tazaDraft = EditorFlujo.crearBorradorEditor({
                  cartItemId: 'taza-1',
                  productId: 10,
                  nombre: 'Taza Mágica',
                  taza: true,
                  remera: false,
                  cantidad: 3,
                  precio: 8000
                });
                const tazaWs = {
                  FRENTE: {
                    archivoClave: 'private/disenos-clientes/taza-art.png',
                    archivoNombre: 'taza-art.png',
                    disenoUrl: '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Ftaza-art.png&token=tok1',
                    contentType: 'image/png',
                    tamanoBytes: 12000,
                    previewStorageKey: 'private/disenos-clientes/mockup-unica.jpg',
                    previewUrl: '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Fmockup-unica.jpg&token=tokMock1',
                    preview: 'data:image/jpeg;base64,MINI_MOCK',
                    transform: { left: 210, top: 190, scaleX: 0.4, scaleY: 0.4, angle: 12 },
                    geometria: { posXPct: 52, posYPct: 48, anguloGrados: 12, anchoCm: 18, altoCm: 9, dpiCalculado: 300 },
                    dpi: 300
                  }
                };
                let cart = EditorFlujo.confirmarBorradorEnCarrito([], tazaDraft, tazaWs, { esRemera: false, isEditMode: false });
                const persistedTaza = sandbox.window.saveCartToStorage(cart);
                assert.strictEqual(persistedTaza[0].unidades.length, 3);
                assert.strictEqual(
                  persistedTaza[0].unidades[0].disenoUrl,
                  '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Ftaza-art.png&token=tok1',
                  'Debe persistir disenoUrl en unidad 0 de cara única'
                );
                assert.strictEqual(
                  persistedTaza[0].unidades[1].disenoUrl,
                  '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Ftaza-art.png&token=tok1',
                  'Debe propagar disenoUrl a unidades clonadas'
                );

                // 2) Remera doble cara + re-guardado eliminando espalda
                const remeraDraft = EditorFlujo.crearBorradorEditor({
                  cartItemId: 'rem-1',
                  productId: 20,
                  nombre: 'Remera Algodón',
                  remera: true,
                  taza: false,
                  cantidad: 2,
                  precio: 15000
                });
                const remeraWs = {
                  FRENTE: {
                    archivoClave: 'private/disenos-clientes/frente.png',
                    archivoNombre: 'frente.png',
                    disenoUrl: '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Ffrente.png&token=tokF',
                    contentType: 'image/png',
                    tamanoBytes: 20000,
                    preview: 'data:image/jpeg;base64,PF',
                    transform: { left: 250, top: 240, angle: 0 },
                    dpi: 300
                  },
                  ESPALDA: {
                    archivoClave: 'private/disenos-clientes/espalda.jpg',
                    archivoNombre: 'espalda.jpg',
                    disenoUrl: '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Fespalda.jpg&token=tokE',
                    contentType: 'image/jpeg',
                    tamanoBytes: 30000,
                    preview: 'data:image/jpeg;base64,PE',
                    transform: { left: 260, top: 230, angle: -15 },
                    dpi: 280
                  }
                };
                cart = EditorFlujo.confirmarBorradorEnCarrito(cart, remeraDraft, remeraWs, { esRemera: true, isEditMode: false });
                assert.strictEqual(cart[1].unidades[0].disenoUrlFrente, remeraWs.FRENTE.disenoUrl);
                assert.strictEqual(cart[1].unidades[0].disenoUrlEspalda, remeraWs.ESPALDA.disenoUrl);

                // Re-guardar eliminando espalda pero conservando frente
                cart = EditorFlujo.confirmarBorradorEnCarrito(
                  cart,
                  cart[1],
                  { FRENTE: remeraWs.FRENTE, ESPALDA: null },
                  { esRemera: true, isEditMode: true }
                );
                assert.strictEqual(cart[1].unidades[0].disenoUrlFrente, remeraWs.FRENTE.disenoUrl);
                assert.strictEqual(cart[1].unidades[0].disenoUrlEspalda, undefined);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, FLUJO_JS_PATH.toString(), UTILIDADES_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en serialización de disenoUrl: " + run.output());
    }

    @Test
    @DisplayName("Hidratación y re-guardado: Editar diseño desde carrito carga la imagen en canvas con su transform y la conserva al guardar")
    void shouldHydrateSavedImageAndTransformOnCanvas_whenOpeningEditorInEditModeFromCart() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH), "Debe existir editor-diseno.js");

        String script = buildEditorHarnessHeader() + """
                const savedDisenoUrl = '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Flogo-frente.png&token=jwt-valid-1';
                const initialCart = [{
                  cartItemId: 'item-edit-1',
                  productId: 42,
                  nombre: 'Remera Sublimada',
                  remera: true,
                  taza: false,
                  tipo: 'FISICO_PERSONALIZADO',
                  categoriaComercial: 'TEXTIL',
                  tecnica: 'SUBLIMACION',
                  tarifaEstampadoId: 1,
                  nombreEstampa: 'Logo bolsillo',
                  medidaCm: '8 x 8',
                  precioBase: 10000,
                  precio: 12000,
                  precioListaUnitario: 12000,
                  cantidad: 1,
                  color: 'Blanco',
                  talle: 'M',
                  unidades: [{
                    archivoClaveFrente: 'private/disenos-clientes/logo-frente.png',
                    archivoNombreFrente: 'logo-frente.png',
                    disenoUrlFrente: savedDisenoUrl,
                    contentTypeFrente: 'image/png',
                    tamanoBytesFrente: 12345,
                    previewStorageKeyFrente: 'private/disenos-clientes/mockup-frente.jpg',
                    previewUrlFrente: '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Fmockup-frente.jpg&token=jwt-mock',
                    previewFrente: 'data:image/jpeg;base64,MOCK_OLD',
                    transformDataFrente: JSON.stringify({ left: 245, top: 215, scaleX: 0.25, scaleY: 0.25, angle: 15 }),
                    dpiFrente: 300
                  }]
                }];

                (async () => {
                  const env = createEditorEnv({
                    search: '?item=item-edit-1&cara=FRENTE',
                    initialCart,
                    tarifas: [
                      { id: 1, nombreEstampa: 'Logo bolsillo', medidaCm: '8 x 8', precioTramo1: 2000 },
                      { id: 2, nombreEstampa: 'Hoja A4', medidaCm: '21 x 29.7', precioTramo1: 5000 }
                    ]
                  });
                  await env.boot();

                  // ASSERT hidratación inicial
                  assert(
                    env.loadedImageUrls.includes(savedDisenoUrl),
                    'fabric.Image.fromURL debe cargar la imagen original desde disenoUrl. Cargadas: ' + JSON.stringify(env.loadedImageUrls)
                  );
                  assert(env.canvas.activeObject, 'La imagen hidratada debe quedar colocada y activa en el canvas');
                  assert.strictEqual(env.canvas.activeObject.angle, 15, 'Debe restaurar el ángulo guardado');
                  assert.strictEqual(Math.round(env.canvas.activeObject.left), 245, 'Debe restaurar left guardado');
                  assert.strictEqual(Math.round(env.canvas.activeObject.top), 215, 'Debe restaurar top guardado');

                  // ACT: cambiar tarifa sin subir imagen nueva y guardar al carrito
                  env.elements.editorTarifaSelect.value = '2';
                  env.elements.editorTarifaSelect.dispatch('change');
                  await env.elements.btnGuardarEIrAlCarrito.dispatchAsync('click');

                  // ASSERT: no se re-subió archivo original, se conservó archivoClaveFrente y disenoUrlFrente, y se actualizó tarifa
                  const originalUploads = env.uploadCalls.filter((u) => !u.isMockup);
                  assert.strictEqual(originalUploads.length, 0, 'No debe re-subir el archivo original si no fue reemplazado');

                  const updatedCart = JSON.parse(env.store.get('mz_cart'));
                  assert.strictEqual(updatedCart.length, 1);
                  assert.strictEqual(updatedCart[0].tarifaEstampadoId, 2, 'Debe guardar la nueva tarifa');
                  assert.strictEqual(updatedCart[0].unidades[0].archivoClaveFrente, 'private/disenos-clientes/logo-frente.png');
                  assert.strictEqual(updatedCart[0].unidades[0].disenoUrlFrente, savedDisenoUrl, 'Debe conservar disenoUrlFrente al re-guardar');
                  assert.strictEqual(env.locationHref, '/carrito');
                })().catch((err) => {
                  console.error(err);
                  process.exit(1);
                });
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(
                script,
                ESCALAS_JS_PATH.toString(),
                FLUJO_JS_PATH.toString(),
                UTILIDADES_JS_PATH.toString(),
                EDITOR_JS_PATH.toString()
        );

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en hidratación y re-guardado en editor-diseno.js: " + run.output());
    }

    @Test
    @DisplayName("Doble cara y eliminación: Alternar FRENTE/ESPALDA hidrata ambas imágenes y eliminar una cara limpia su disenoUrl sin perder la otra")
    void shouldHydrateBothFacesAndClearDeletedFaceOnly_whenEditingDoubleFaceRemera() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH), "Debe existir editor-diseno.js");

        String script = buildEditorHarnessHeader() + """
                const urlF = '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Ff.png&token=tF';
                const urlE = '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Fe.png&token=tE';
                const initialCart = [{
                  cartItemId: 'rem-doble-1',
                  productId: 50,
                  nombre: 'Remera Doble',
                  remera: true,
                  taza: false,
                  tipo: 'FISICO_PERSONALIZADO',
                  categoriaComercial: 'TEXTIL',
                  tecnica: 'SUBLIMACION',
                  tarifaEstampadoId: 1,
                  precioBase: 10000,
                  precio: 14000,
                  cantidad: 1,
                  unidades: [{
                    archivoClaveFrente: 'private/disenos-clientes/f.png',
                    archivoNombreFrente: 'f.png',
                    disenoUrlFrente: urlF,
                    contentTypeFrente: 'image/png',
                    tamanoBytesFrente: 500,
                    transformDataFrente: JSON.stringify({ left: 240, top: 210, angle: 0 }),
                    archivoClaveEspalda: 'private/disenos-clientes/e.png',
                    archivoNombreEspalda: 'e.png',
                    disenoUrlEspalda: urlE,
                    contentTypeEspalda: 'image/png',
                    tamanoBytesEspalda: 600,
                    transformDataEspalda: JSON.stringify({ left: 250, top: 220, angle: -10 })
                  }]
                }];

                (async () => {
                  const env = createEditorEnv({
                    search: '?item=rem-doble-1&cara=FRENTE',
                    initialCart,
                    tarifas: [{ id: 1, nombreEstampa: 'A4', medidaCm: '21 x 29.7', precioTramo1: 4000 }]
                  });
                  await env.boot();

                  assert(env.loadedImageUrls.includes(urlF), 'Debe hidratar FRENTE inicialmente');

                  // Cambiar a pestaña ESPALDA
                  env.elements.tabEspalda.dispatch('click');
                  await env.flush();
                  assert(env.loadedImageUrls.includes(urlE), 'Debe hidratar ESPALDA al cambiar de pestaña');
                  assert.strictEqual(env.canvas.activeObject.angle, -10, 'Debe restaurar ángulo de ESPALDA');

                  // Eliminar diseño de ESPALDA y guardar
                  env.elements.btnEliminar.dispatch('click');
                  await env.elements.btnGuardarEIrAlCarrito.dispatchAsync('click');

                  const updatedCart = JSON.parse(env.store.get('mz_cart'));
                  assert.strictEqual(updatedCart[0].unidades[0].archivoClaveFrente, 'private/disenos-clientes/f.png');
                  assert.strictEqual(updatedCart[0].unidades[0].disenoUrlFrente, urlF, 'Debe mantener disenoUrlFrente intacta');
                  assert.strictEqual(updatedCart[0].unidades[0].archivoClaveEspalda, undefined, 'Debe limpiar archivoClaveEspalda');
                  assert.strictEqual(updatedCart[0].unidades[0].disenoUrlEspalda, undefined, 'Debe limpiar disenoUrlEspalda');
                })().catch((err) => {
                  console.error(err);
                  process.exit(1);
                });
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(
                script,
                ESCALAS_JS_PATH.toString(),
                FLUJO_JS_PATH.toString(),
                UTILIDADES_JS_PATH.toString(),
                EDITOR_JS_PATH.toString()
        );

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en hidratación doble cara y eliminación: " + run.output());
    }

    @Test
    @DisplayName("Fallback legado: Editar ítem privado sin disenoUrl muestra aviso y conserva archivoClave al re-guardar")
    void shouldPreserveArchivoClaveAndShowInfoMessage_whenEditingLegacyItemWithoutDisenoUrl() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH), "Debe existir editor-diseno.js");

        String script = buildEditorHarnessHeader() + """
                const initialCart = [{
                  cartItemId: 'legacy-1',
                  productId: 77,
                  nombre: 'Taza Legada',
                  remera: false,
                  taza: true,
                  tipo: 'FISICO_PERSONALIZADO',
                  categoriaComercial: 'TAZA',
                  tecnica: 'SUBLIMACION',
                  tarifaEstampadoId: 3,
                  precioBase: 6000,
                  precio: 8000,
                  cantidad: 1,
                  unidades: [{
                    cara: 'UNICA',
                    archivoClave: 'private/disenos-clientes/legacy.png',
                    archivoNombre: 'legacy.png',
                    contentType: 'image/png',
                    tamanoBytes: 9000,
                    preview: 'data:image/jpeg;base64,OLD_MOCKUP'
                  }]
                }];

                (async () => {
                  const env = createEditorEnv({
                    search: '?item=legacy-1&cara=FRENTE',
                    initialCart,
                    tarifas: [{ id: 3, nombreEstampa: 'Taza completa', medidaCm: '20 x 9.5', precioTramo1: 2000 }]
                  });
                  await env.boot();

                  assert.strictEqual(env.canvas.activeObject, null, 'No debe inyectar el mockup en la zona de impresión');
                  assert(
                    env.elements.editorStatusMsg.textContent.includes('legacy.png'),
                    'Debe informar que el archivo legado está guardado de forma privada'
                  );

                  await env.elements.btnGuardarEIrAlCarrito.dispatchAsync('click');
                  const updatedCart = JSON.parse(env.store.get('mz_cart'));
                  assert.strictEqual(updatedCart[0].unidades[0].archivoClave, 'private/disenos-clientes/legacy.png');
                  assert.strictEqual(updatedCart[0].unidades[0].preview, 'data:image/jpeg;base64,OLD_MOCKUP');
                })().catch((err) => {
                  console.error(err);
                  process.exit(1);
                });
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(
                script,
                ESCALAS_JS_PATH.toString(),
                FLUJO_JS_PATH.toString(),
                UTILIDADES_JS_PATH.toString(),
                EDITOR_JS_PATH.toString()
        );

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en compatibilidad con ítems legados: " + run.output());
    }

    @Test
    @DisplayName("Transición desde carrito: Enlace Editar diseño abre cara=ESPALDA si la remera solo tiene diseño en espalda")
    void shouldOpenEditLinkOnEspaldaFace_whenRemeraHasOnlyEspaldaDesignInCart() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(CARRITO_JS_PATH), "Debe existir carrito.js");

        String script = """
                const assert = require('assert');
                const fs = require('fs');
                const vm = require('vm');
                const carritoSrc = fs.readFileSync(process.argv[2], 'utf8');

                const domReadyListeners = [];
                const listEl = { innerHTML: '', addEventListener: () => {} };
                const sandbox = {
                  console,
                  encodeURIComponent,
                  money: (n) => '$' + n,
                  mzCart: { items: [], render: () => {}, save: () => {}, cotizarEnServidor: () => Promise.resolve(null) },
                  document: {
                    addEventListener: (ev, fn) => { if (ev === 'DOMContentLoaded') domReadyListeners.push(fn); },
                    getElementById: (id) => (id === 'cartItemsList' ? listEl : null)
                  }
                };
                sandbox.window = sandbox;
                vm.runInNewContext(carritoSrc, sandbox);
                domReadyListeners.forEach((fn) => fn());

                sandbox.window.renderCartPage([
                  {
                    cartItemId: 'rem-espalda-only',
                    nombre: 'Remera Negra',
                    remera: true,
                    tipo: 'FISICO_PERSONALIZADO',
                    cantidad: 1,
                    precio: 15000,
                    unidades: [{ archivoClaveEspalda: 'private/disenos-clientes/esp.png' }]
                  },
                  {
                    cartItemId: 'rem-frente',
                    nombre: 'Remera Blanca',
                    remera: true,
                    tipo: 'FISICO_PERSONALIZADO',
                    cantidad: 1,
                    precio: 15000,
                    unidades: [{ archivoClaveFrente: 'private/disenos-clientes/fr.png' }]
                  }
                ]);

                assert(
                  listEl.innerHTML.includes('/editor?item=rem-espalda-only&cara=ESPALDA'),
                  'Debe abrir directamente cara=ESPALDA cuando solo hay diseño en espalda. HTML: ' + listEl.innerHTML
                );
                assert(
                  listEl.innerHTML.includes('/editor?item=rem-frente&cara=FRENTE'),
                  'Debe abrir cara=FRENTE cuando hay diseño en frente'
                );
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, CARRITO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en enlace Editar diseño de carrito.js: " + run.output());
    }

    @Test
    @DisplayName("Reemplazo en edición: Subir nueva imagen reemplaza archivoClave y disenoUrl previos al guardar")
    void shouldReplaceArchivoClaveAndDisenoUrl_whenUploadingNewImageInEditMode() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH), "Debe existir editor-diseno.js");

        String script = buildEditorHarnessHeader() + """
                const oldUrl = '/api/publico/disenos/preview?storageKey=private%2Fdisenos-clientes%2Fv1.png&token=oldTok';
                const initialCart = [{
                  cartItemId: 'replace-1',
                  productId: 88,
                  nombre: 'Taza Blanca',
                  remera: false,
                  taza: true,
                  tipo: 'FISICO_PERSONALIZADO',
                  categoriaComercial: 'TAZA',
                  tecnica: 'SUBLIMACION',
                  tarifaEstampadoId: 3,
                  precioBase: 6000,
                  precio: 8000,
                  cantidad: 1,
                  unidades: [{
                    cara: 'UNICA',
                    archivoClave: 'private/disenos-clientes/v1.png',
                    archivoNombre: 'v1.png',
                    disenoUrl: oldUrl,
                    contentType: 'image/png',
                    tamanoBytes: 5000
                  }]
                }];

                (async () => {
                  const env = createEditorEnv({
                    search: '?item=replace-1&cara=FRENTE',
                    initialCart,
                    tarifas: [{ id: 3, nombreEstampa: 'Taza', medidaCm: '20 x 9.5', precioTramo1: 2000 }]
                  });
                  await env.boot();
                  assert(env.loadedImageUrls.includes(oldUrl), 'Debe hidratar imagen v1 inicialmente');

                  // ACT: subir nueva imagen v2.png y guardar
                  const fakeFile = { name: 'v2.png', type: 'image/png', size: 7777 };
                  env.elements.editorFileInput.dispatch('change', { target: { files: [fakeFile] } });
                  await env.flush();
                  await env.elements.btnGuardarEIrAlCarrito.dispatchAsync('click');

                  // ASSERT
                  const originalUploads = env.uploadCalls.filter((u) => !u.isMockup);
                  assert.strictEqual(originalUploads.length, 1, 'Debe subir exactamente el nuevo archivo original');
                  const updatedCart = JSON.parse(env.store.get('mz_cart'));
                  assert.strictEqual(updatedCart[0].unidades[0].archivoClave, 'private/disenos-clientes/v2.png');
                  assert(
                    updatedCart[0].unidades[0].disenoUrl.includes('v2.png'),
                    'Debe actualizar disenoUrl al nuevo archivo subido'
                  );
                })().catch((err) => {
                  console.error(err);
                  process.exit(1);
                });
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(
                script,
                ESCALAS_JS_PATH.toString(),
                FLUJO_JS_PATH.toString(),
                UTILIDADES_JS_PATH.toString(),
                EDITOR_JS_PATH.toString()
        );

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo en reemplazo de imagen en modo edición: " + run.output());
    }

    private String buildEditorHarnessHeader() {
        return """
                const assert = require('assert');
                const fs = require('fs');
                const vm = require('vm');
                const EditorEscalas = require(process.argv[2]);
                const EditorFlujo = require(process.argv[3]);
                const utilidadesSrc = fs.readFileSync(process.argv[4], 'utf8');
                const editorSrc = fs.readFileSync(process.argv[5], 'utf8');

                function makeEl(id, extra = {}) {
                  const listeners = {};
                  const attrs = {};
                  const classes = new Set();
                  const children = [];
                  return Object.assign({
                    id,
                    value: '',
                    textContent: '',
                    className: '',
                    disabled: false,
                    hidden: false,
                    style: { setProperty: function (k, v) { this[k] = v; } },
                    dataset: {},
                    children,
                    classList: {
                      toggle: (c, f) => { if (f === undefined) { if (classes.has(c)) classes.delete(c); else classes.add(c); } else if (f) classes.add(c); else classes.delete(c); },
                      add: (c) => classes.add(c),
                      remove: (c) => classes.delete(c),
                      contains: (c) => classes.has(c)
                    },
                    setAttribute: (k, v) => { attrs[k] = String(v); },
                    getAttribute: (k) => attrs[k] || null,
                    removeAttribute: (k) => { delete attrs[k]; },
                    appendChild: (c) => { children.push(c); return c; },
                    replaceChildren: () => { children.length = 0; },
                    querySelectorAll: () => [],
                    addEventListener: (ev, fn) => { (listeners[ev] = listeners[ev] || []).push(fn); },
                    dispatch: (ev, payload = {}) => { (listeners[ev] || []).forEach((fn) => fn(Object.assign({ preventDefault: () => {} }, payload))); },
                    dispatchAsync: async (ev, payload = {}) => {
                      for (const fn of (listeners[ev] || [])) {
                        await fn(Object.assign({ preventDefault: () => {} }, payload));
                      }
                    }
                  }, extra);
                }

                function createEditorEnv({ search, initialCart, tarifas }) {
                  const store = new Map();
                  store.set('mz_cart', JSON.stringify(initialCart));
                  const sessionMap = new Map();
                  const loadedImageUrls = [];
                  const uploadCalls = [];

                  const tabFrente = makeEl('tabFrente', { dataset: { cara: 'FRENTE' } });
                  const tabEspalda = makeEl('tabEspalda', { dataset: { cara: 'ESPALDA' } });
                  const editorTabs = makeEl('editorTabs', { querySelectorAll: () => [tabFrente, tabEspalda] });

                  const elements = {
                    editorCanvas: makeEl('editorCanvas'),
                    editorCanvasStage: makeEl('editorCanvasStage', { clientWidth: 500 }),
                    editorFileInput: makeEl('editorFileInput'),
                    btnEliminar: makeEl('btnEliminar'),
                    btnCentrar: makeEl('btnCentrar'),
                    btnRotarIzq: makeEl('btnRotarIzq'),
                    btnRotarDer: makeEl('btnRotarDer'),
                    btnResetRotacion: makeEl('btnResetRotacion'),
                    inputAnguloRotacion: makeEl('inputAnguloRotacion', { value: '0' }),
                    editorAnguloValor: makeEl('editorAnguloValor'),
                    qualityBadge: makeEl('qualityBadge'),
                    editorStatusMsg: makeEl('editorStatusMsg'),
                    editorA11yStatus: makeEl('editorA11yStatus'),
                    editorTarifaSelect: makeEl('editorTarifaSelect'),
                    editorTarifaGroup: makeEl('editorTarifaGroup'),
                    editorTarifaLabel: makeEl('editorTarifaLabel'),
                    editorTarifaHint: makeEl('editorTarifaHint'),
                    editorDimensionesFisicasBadge: makeEl('editorDimensionesFisicasBadge'),
                    editorProductTitle: makeEl('editorProductTitle'),
                    editorProductVariantsBadge: makeEl('editorProductVariantsBadge'),
                    editorTabs,
                    tabFrente,
                    tabEspalda,
                    btnGuardarEIrAlCarrito: makeEl('btnGuardarEIrAlCarrito'),
                    btnGuardarYSeguir: makeEl('btnGuardarYSeguir'),
                    btnCerrarEditor: makeEl('btnCerrarEditor')
                  };

                  const canvas = {
                    objects: [],
                    activeObject: null,
                    backgroundColor: null,
                    on: () => {},
                    clear: function () { this.objects = []; this.activeObject = null; },
                    add: function (o) { this.objects.push(o); },
                    remove: function (o) { this.objects = this.objects.filter((x) => x !== o); if (this.activeObject === o) this.activeObject = null; },
                    setBackgroundImage: function (img, cb) { this.bg = img; if (cb) cb(); },
                    setActiveObject: function (o) { this.activeObject = o; },
                    discardActiveObject: function () {},
                    renderAll: function () {},
                    setDimensions: function () {},
                    toDataURL: function () { return 'data:image/jpeg;base64,AAAA'; }
                  };

                  function makeFabricObj(props = {}) {
                    return Object.assign({
                      width: 1000,
                      height: 1000,
                      left: 0,
                      top: 0,
                      scaleX: 1,
                      scaleY: 1,
                      angle: 0,
                      set: function (p) { Object.assign(this, p); return this; },
                      setCoords: function () {},
                      setControlsVisibility: function () {},
                      getScaledWidth: function () { return (this.width || 100) * (this.scaleX || 1); },
                      getScaledHeight: function () { return (this.height || 100) * (this.scaleY || 1); }
                    }, props);
                  }

                  const fabric = {
                    Canvas: function () { return canvas; },
                    Rect: function (p) { return makeFabricObj(p); },
                    Image: {
                      fromURL: function (url, cb) {
                        loadedImageUrls.push(url);
                        Promise.resolve().then(() => cb(makeFabricObj({ width: 1000, height: 1000, src: url })));
                      }
                    }
                  };

                  const domReady = [];
                  const env = {
                    store,
                    elements,
                    canvas,
                    loadedImageUrls,
                    uploadCalls,
                    locationHref: '',
                    flush: async () => { for (let i = 0; i < 12; i++) await new Promise((r) => setTimeout(r, 0)); }
                  };

                  class FakeFormData {
                    constructor() { this.entries = []; }
                    append(k, v, name) { this.entries.push({ k, v, name: name || (v && v.name) || '' }); }
                  }

                  const sandbox = {
                    console,
                    URLSearchParams,
                    Blob,
                    Uint8Array,
                    FormData: FakeFormData,
                    FileReader: class FakeFileReader {
                      readAsDataURL(file) {
                        Promise.resolve().then(() => {
                          if (this.onload) this.onload({ target: { result: 'data:image/png;base64,NEW_IMAGE_DATA' } });
                        });
                      }
                    },
                    atob: (b64) => Buffer.from(b64, 'base64').toString('binary'),
                    encodeURIComponent,
                    EditorEscalas,
                    EditorFlujo,
                    fabric,
                    localStorage: {
                      getItem: (k) => (store.has(k) ? store.get(k) : null),
                      setItem: (k, v) => store.set(k, String(v))
                    },
                    sessionStorage: {
                      getItem: (k) => (sessionMap.has(k) ? sessionMap.get(k) : null),
                      setItem: (k, v) => sessionMap.set(k, String(v)),
                      removeItem: (k) => sessionMap.delete(k)
                    },
                    history: { replaceState: () => {} },
                    location: {
                      search,
                      get href() { return env.locationHref; },
                      set href(v) { env.locationHref = v; }
                    },
                    document: {
                      addEventListener: (ev, fn) => { if (ev === 'DOMContentLoaded') domReady.push(fn); },
                      getElementById: (id) => elements[id] || null,
                      querySelector: () => null,
                      querySelectorAll: () => [],
                      createElement: (tag) => makeEl(tag)
                    },
                    innerWidth: 1200,
                    addEventListener: () => {},
                    fetch: async (url, opts = {}) => {
                      if (String(url).startsWith('/api/publico/tarifas')) {
                        return { ok: true, json: async () => tarifas };
                      }
                      if (String(url).startsWith('/api/publico/disenos/upload')) {
                        const fileEntry = opts.body && opts.body.entries ? opts.body.entries.find((e) => e.k === 'file') : null;
                        const fileName = fileEntry ? fileEntry.name : 'archivo.png';
                        const isMockup = fileName.startsWith('mockup-');
                        uploadCalls.push({ url, fileName, isMockup });
                        const key = `private/disenos-clientes/${fileName}`;
                        return {
                          ok: true,
                          json: async () => isMockup
                            ? { storageKey: key, clave: key, nombreOriginal: fileName, contentType: 'image/jpeg', tamanoBytes: 100, previewUrl: `/api/publico/disenos/preview?storageKey=${encodeURIComponent(key)}&token=mockTok` }
                            : { storageKey: key, clave: key, nombreOriginal: fileName, contentType: 'image/png', tamanoBytes: 200, disenoUrl: `/api/publico/disenos/preview?storageKey=${encodeURIComponent(key)}&token=artTok` }
                        };
                      }
                      return { ok: false, json: async () => ({}) };
                    }
                  };
                  sandbox.window = sandbox;

                  vm.runInNewContext(utilidadesSrc, sandbox);
                  vm.runInNewContext(editorSrc, sandbox);

                  env.boot = async () => {
                    for (const fn of domReady) fn();
                    await env.flush();
                  };
                  return env;
                }
                """;
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String... args) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-edit-hydrate-", ".cjs");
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
