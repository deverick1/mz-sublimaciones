# Plan de Implementación — [M13] Accesibilidad Táctil/Teclado, Responsive y Cierre E2E v3.2

**Módulo:** `M13` (`v3-13-verificacion-e2e-responsive-editor`)  
**Guía Maestra:** [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md)  
**Metodología:** ATDD $\rightarrow$ TDD RED $\rightarrow$ TDD GREEN $\rightarrow$ TDD REFACTOR (`atdd-tdd-aaa-specialist` + `modern-web-guidance` `accessibility` y `form-factor-adaptation`)

---

## 1. Arquitectura de Cambios y Diagrama E2E

```mermaid
flowchart LR
    T["Puntero Táctil<br>(pointer: coarse)"] -->|obtenerConfigControlesCanvas| F["Fabric.js<br>touchCornerSize: 36<br>rotatingPointOffset: 44"]
    K["Teclado sobre<br>#editorCanvasStage"] -->|calcularDesplazamientoTeclado<br>Arrow +/-2px, Shift +/-10px<br>Home centrar, '['/']' rotar| C["acotarObjetoEnZona<br>+ Render"]
    C --> A11Y["#editorA11yStatus<br>(debounce 180ms<br>aria-live=polite)"]
    C --> GEOM["M11 EditorFlujo<br>calcularGeometriaNormalizada"]
    GEOM --> CART["M11 CarritoEstado<br>+/- Cantidad compartida"]
    CART --> CHK["M12 extraerArchivosV3Item<br>-> V6 DetallePedidoArchivo"]
```

---

## 2. Contrato Técnico de Nuevos Helpers en `editor-escalas.js`

1. **`EditorEscalas.calcularDesplazamientoTeclado(key, shiftKey)`**
   - `ArrowUp` $\rightarrow$ `{ dx: 0, dy: -(shiftKey ? 10 : 2) }`
   - `ArrowDown` $\rightarrow$ `{ dx: 0, dy: +(shiftKey ? 10 : 2) }`
   - `ArrowLeft` $\rightarrow$ `{ dx: -(shiftKey ? 10 : 2), dy: 0 }`
   - `ArrowRight` $\rightarrow$ `{ dx: +(shiftKey ? 10 : 2), dy: 0 }`
   - Cualquier otra tecla $\rightarrow$ `null`

2. **`EditorEscalas.obtenerConfigControlesCanvas(isCoarsePointer)`**
   - `true` (táctil): `{ cornerSize: 18, touchCornerSize: 36, padding: 14, rotatingPointOffset: 44 }`
   - `false` (mouse/escritorio): `{ cornerSize: 12, touchCornerSize: 28, padding: 10, rotatingPointOffset: 36 }`

---

## 3. Archivos a Crear / Modificar en Fases TDD

| Fase | Archivo | Propósito |
| :---: | :--- | :--- |
| `TDD RED` | `src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM13Test.java` | Tests AAA: contratos MockMvc `/editor` + `CA-01..CA-05`, matriz parametrizada teclado (`Node.js`), controles táctiles, CSS contracts y flujo E2E integrado (`vm` sobre `editor-escalas.js` + `editor-flujo.js` + `carrito-estado.js`). |
| `TDD GREEN` | `src/main/resources/static/js/modulos/editor-escalas.js` | Funciones puras UMD `calcularDesplazamientoTeclado` y `obtenerConfigControlesCanvas`. |
| `TDD GREEN` | `src/main/resources/templates/tienda/editor-diseno.html` | Envoltorio `#editorCanvasStage` enfocable, ayuda `#editorCanvasHelp`, live region `#editorA11yStatus` y `aria-describedby="editorTarifaHint"` en `#editorTarifaSelect`. |
| `TDD GREEN` | `src/main/resources/static/js/editor-diseno.js` | Detección `pointer: coarse`, estilo dinámico Fabric, eventos `keydown` en `#editorCanvasStage` (flechas, `Home`, `[`/`]`, `0`), debounce live-region, teclado `ArrowLeft`/`ArrowRight` en `#editorTabs` y recálculo responsive descontando `#editorCanvasHelp`. |
| `TDD GREEN` | `src/main/resources/static/css/editor-diseno.css` | `.visually-hidden`, `touch-action: none` exclusivo al lienzo, `#editorCanvasStage:focus-visible`, `@container editor-sidebar`, `@media (pointer: coarse)` con objetivos `>= 48px` y `max(1rem, 1em)` en `<select>`, remoción de `overflow-x: hidden` en móvil y `env(safe-area-inset-bottom)`. |
| `Cierre` | `docs/requirements/v3-13-verificacion-e2e-responsive-editor/walkthrough.md` + `docs/ROADMAP-MODULOS-MVP-V3.md` | Evidencia real de ejecución (`./mvnw.cmd test`) y cierre formal de v3.2 (`13/13`). |

---

## 4. Plan de Verificación (Post-Edición)

1. Confirmar **RED** con `./mvnw.cmd test -Dtest=EditorDisenoGelatoM13Test` antes de modificar código de producción.
2. Confirmar **GREEN** con `./mvnw.cmd test -Dtest=EditorDisenoGelatoM13Test` tras la implementación.
3. Ejecutar la **suite completa** `./mvnw.cmd test` verificando `0 Failures, 0 Errors, 0 Skipped` en todos los módulos (`M01`–`M13`, `ViewRenderingTest` con `node --check`, `CartStorageQuotaTest`, `ProductionHardeningTest`).
