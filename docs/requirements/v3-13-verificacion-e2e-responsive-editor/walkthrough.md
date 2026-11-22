# Walkthrough de Verificación — [M13] Accesibilidad Táctil/Teclado, Responsive y Cierre E2E Editor Gelato v3.2

**Módulo:** `M13` (`v3-13-verificacion-e2e-responsive-editor`)  
**Estado:** ✅ **Completado — Extensión Editor Gelato v3.2 Cerrada (`13/13` módulos en verde)**  
**Fecha:** `2026-11-21`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Lienzo Enfocable, Ayudas Programáticas y Región Viva (`CA-01`, `CA-02`)
- [**`editor-diseno.html`**](../../../src/main/resources/templates/tienda/editor-diseno.html): envuelve `<canvas id="editorCanvas">` dentro de `<div id="editorCanvasStage" class="canvas-wrapper" tabindex="0" role="region" aria-label="Lienzo interactivo de estampa" aria-describedby="editorCanvasHelp">`, añade la guía visible `#editorCanvasHelp`, centraliza los anuncios de estado en `<div id="editorA11yStatus" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true">` y conecta `#editorTarifaSelect` con `#editorTarifaHint` mediante `aria-describedby`.
- [**`editor-escalas.js`**](../../../src/main/resources/static/js/modulos/editor-escalas.js): incorpora funciones puras UMD `calcularDesplazamientoTeclado(key, shiftKey)` (`Arrow*` $\pm 2\text{ px}$ / `Shift+Arrow*` $\pm 10\text{ px}$ / otras teclas `null`) y `obtenerConfigControlesCanvas(isCoarsePointer)`.
- [**`editor-diseno.js`**](../../../src/main/resources/static/js/editor-diseno.js): conecta atajos en `#editorCanvasStage` (flechas, `Home` para centrar, `[`/`]` para rotar `±5°` o `±15°`, `0` para restablecer) evitando interceptar controles de formulario, añade `ArrowLeft`/`ArrowRight` en `#editorTabs` (`role="tablist"`), acota todo desplazamiento con `acotarObjetoEnZona` y anuncia cambios con debounce de `180 ms` sobre `#editorA11yStatus`.

### Ergonomía Táctil Fabric.js & CSS Responsive desde 320 px (`CA-03`, `CA-04`)
- [**`editor-diseno.js`**](../../../src/main/resources/static/js/editor-diseno.js): detecta dispositivos táctiles (`pointer: coarse`, `ontouchstart`, `maxTouchPoints`) y aplica dinámicamente tiradores ampliados (`cornerSize: 18`, `touchCornerSize: 36`, `padding: 14`, `rotatingPointOffset: 44`), además de descontar la altura de `#editorCanvasHelp` en `ajustarCanvasResponsive()`.
- [**`editor-diseno.css`**](../../../src/main/resources/static/css/editor-diseno.css): implementa la utilidad `.visually-hidden:where(:not(:focus-within, :active))`, acota `touch-action: none` exclusivamente al lienzo y sus elementos `<canvas>`, define `#editorCanvasStage:focus-visible`, usa `@container editor-sidebar (inline-size < 340px)` y `@media (pointer: coarse)` (`--editor-target-size: 48px`, `font-size: max(1rem, 1em)` en `.editor-select`), respeta `env(safe-area-inset-bottom)` y remueve `overflow-x: hidden` en `body.editor-page` móvil.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de la suite Maven tras todos los cambios (`./mvnw.cmd test`):

```text
Tests run: 496, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 20.957 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| [`EditorDisenoGelatoM13Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM13Test.java) *(nuevo M13)* | `12` | ✅ 0 fallos | Contratos MockMvc `/editor` (`#editorCanvasStage`, `#editorCanvasHelp`, `#editorA11yStatus`, sin `#btnAjustar`), matriz parametrizada (`8` combinaciones `Arrow*` + `Shift` + teclas ignoradas), `obtenerConfigControlesCanvas`, contratos CSS/JS responsive y pipeline **E2E real v3.2** completo (`editor-escalas.js` + `editor-flujo.js` + `carrito-estado.js` hasta incremento `+` a 5 u. y payload Checkout). |
| [`EditorDisenoGelatoM10Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM10Test.java) | `16` | ✅ 0 fallos | Escalas bloqueadas de las 10 tarifas V2, tiradores `CONTROLES_SOLO_ROTACION`, clipping y DPI físico. |
| [`EditorDisenoGelatoM11Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM11Test.java) | `14` | ✅ 0 fallos | Borrador `mz_editor_draft`, doble cara `FRENTE`/`ESPALDA`, salidas duales y compartido por cantidad `+`/`-`. |
| [`EditorGeometriaTallerM12Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorGeometriaTallerM12Test.java) | `14` | ✅ 0 fallos | Persistencia Flyway `V6`, validación rangos `400 BAD_REQUEST` y Cola de Taller sin costos al `EMPLEADO`. |
| [`ViewRenderingTest`](../../../src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) + [`CartStorageQuotaTest`](../../../src/test/java/com/analista/mzsublimaciones/CartStorageQuotaTest.java) + [`ProductionHardeningTest`](../../../src/test/java/com/analista/mzsublimaciones/ProductionHardeningTest.java) | `39` | ✅ 0 fallos | Renderizado Thymeleaf completo, `node --check` sobre los 18 JS, cuota `localStorage` y cabeceras de seguridad. |
| Resto de suites (`M01`–`M08` y legado) | `401` | ✅ 0 fallos | Integridad total del proyecto (`496/496` en verde). |

---

## 3. Cumplimiento de Criterios de Aceptación (`M13`)

| Criterio | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` Lienzo enfocable + live region + `aria-describedby` | ✅ | `editor-diseno.html` + `EditorDisenoGelatoM13Test` |
| `CA-02` Teclado `2 px` / `10 px`, atajos y navegación `tablist` | ✅ | `EditorEscalas.calcularDesplazamientoTeclado` + `editor-diseno.js` |
| `CA-03` Tiradores táctiles Fabric.js `pointer: coarse` | ✅ | `EditorEscalas.obtenerConfigControlesCanvas` + `aplicarEstiloControlesCanvas()` |
| `CA-04` CSS `touch-action`, Container Queries, `safe-area` e higiene móvil | ✅ | `editor-diseno.css` + verificación estática M13 |
| `CA-05` Pipeline E2E v3.2 y suite completa en verde | ✅ | `./mvnw.cmd test`: **`496/496`** (`0` fallos, `0` errores, `0` omitidos) |
