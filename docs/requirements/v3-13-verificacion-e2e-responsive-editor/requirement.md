# Requerimiento de Negocio — [M13] Accesibilidad Táctil/Teclado, Responsive y Verificación E2E Editor Gelato v3.2

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M13` *(Cierre v3.2)* |
| **Module Slug** | `v3-13-verificacion-e2e-responsive-editor` |
| **Guía Maestra** | [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Dependencias** | `M10` (`✅`), `M11` (`✅`), `M12` (`✅`), guías `/modern-web-guidance` (`accessibility`, `form-factor-adaptation`) |
| **Base Tecnológica** | Fabric.js `5.3.1`, CSS Container Queries + `@media (pointer: coarse)`, ARIA Live Region, Node/Spring Boot Test + MockMvc |

---

## 2. Historias de Usuario

1. **HU-01 — Como Usuario con movilidad reducida o usuario avanzado de teclado en `/editor`,**  
   **necesito** poder enfocar el lienzo del editor (`Tab`), leer sus instrucciones y mover (`Flechas` = `2 px`, `Shift + Flechas` = `10 px`), centrar (`Inicio`) y rotar (`[` / `]`, `0`) mi diseño con retroalimentación hablada (`aria-live="polite"`) y navegar las pestañas `Frente`/`Espalda` con flechas laterales,  
   **para** personalizar mi prenda con exactitud milimétrica sin depender exclusivamente de un mouse.

2. **HU-02 — Como Cliente desde celular o tablet (`pointer: coarse`, `320 px – 767 px`),**  
   **necesito** tiradores de rotación táctiles suficientemente amplios sobre Fabric.js (`touchCornerSize >= 32`), botones e inputs con área táctil `>= 48 px`, aislamiento del gesto de arrastre en el canvas (`touch-action: none` acotado al lienzo sin bloquear el scroll del resto de la página) y un selector `<select>` con tipografía `>= 16 px`,  
   **para** posicionar y rotar mi estampa cómodamente con el dedo sin zooms involuntarios ni controles cortados.

3. **HU-03 — Como Equipo de Ingeniería / QA (`atdd-tdd-aaa-specialist`),**  
   **necesito** una prueba automatizada de integración E2E que encadene el ciclo completo `M10 -> M11 -> M12 -> M13` (borrador $\rightarrow$ escala bloqueada por tarifa $\rightarrow$ ajuste por teclado + clamping $\rightarrow$ rotación normalizada $\rightarrow$ confirmación al carrito $\rightarrow$ incremento de cantidad `+` compartiendo diseño sin bloat Base64 $\rightarrow$ payload checkout) junto con la regresión total Maven,  
   **para** certificar la estabilidad de producción de la extensión Gelato v3.2.

---

## 3. Criterios de Aceptación

### `CA-01` — Lienzo Enfocable, Descripción Programática y Live Region Centralizada
1. [`editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html) envuelve `<canvas id="editorCanvas">` dentro de `<div id="editorCanvasStage" class="canvas-wrapper" tabindex="0" role="region" aria-label="Lienzo interactivo de estampa" aria-describedby="editorCanvasHelp">`.
2. Incluye instrucciones breves visibles `<p id="editorCanvasHelp" class="editor-canvas-help">` y la región viva centralizada `<div id="editorA11yStatus" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true">`.
3. `#editorTarifaSelect` enlaza su ayuda mediante `aria-describedby="editorTarifaHint"`.
4. Se mantienen intactos todos los IDs de contrato `M10`/`M11` y continúa ausente `id="btnAjustar"`.

### `CA-02` — Ajuste Fino por Teclado y Navegación ARIA en Pestañas (`editor-escalas.js` + `editor-diseno.js`)
1. `EditorEscalas.calcularDesplazamientoTeclado(key, shiftKey)` devuelve `{ dx, dy }` con paso `2` (`±2 px`) para `ArrowUp`/`ArrowDown`/`ArrowLeft`/`ArrowRight`, paso `10` (`±10 px`) cuando `shiftKey === true`, y `null` para cualquier otra tecla.
2. El evento `keydown` sobre `#editorCanvasStage` (ignorando foco en `<input>`, `<select>`, `<textarea>` o `contentEditable`) aplica el desplazamiento, acota dentro de la zona imprimible con `acotarObjetoEnZona`, marca `window.hasUnsavedChanges = true` y anuncia el cambio con debounce en `#editorA11yStatus`.
3. Las teclas `Home` (centrar estampa), `[` / `]` (rotar `∓5°`, o `∓15°` con `Shift`) y `0` (restablecer `0°`) operan de forma accesible sobre el objeto activo sin interceptar `Tab`, `Enter`, `Escape` ni `Space`.
4. `#editorTabs` (`role="tablist"`) soporta navegación `ArrowLeft` / `ArrowRight` entre las pestañas `.tab-btn` conforme a WCAG 4.1.2.

### `CA-03` — Ergonomía Táctil Fabric.js (`@media (pointer: coarse)`)
1. `EditorEscalas.obtenerConfigControlesCanvas(isCoarsePointer)` devuelve parámetros ampliados cuando `isCoarsePointer === true`: `cornerSize: 18`, `touchCornerSize: 36`, `padding: 14`, `rotatingPointOffset: 44`; y valores desktop (`cornerSize: 12`, `touchCornerSize: 28`, `padding: 10`, `rotatingPointOffset: 36`) en punteros finos.
2. [`editor-diseno.js`](../../../src/main/resources/static/js/editor-diseno.js) detecta punteros táctiles (`matchMedia('(pointer: coarse)')`, `'ontouchstart' in window` o `maxTouchPoints > 0`) y escucha cambios dinámicos para actualizar controles sin recargar la página.

### `CA-04` — CSS Responsive, Contenedores e Higiene Anti-Recorte (`320 px+`)
1. [`editor-diseno.css`](../../../src/main/resources/static/css/editor-diseno.css) acota `touch-action: none` exclusivamente a `.canvas-wrapper`, `.canvas-wrapper canvas` y `.canvas-wrapper .upper-canvas`, permitiendo desplazamiento vertical normal fuera del lienzo.
2. En móvil (`max-width: 767px`) elimina `overflow-x: hidden` en `body.editor-page` (reemplazado por `overflow-x: visible; overflow-wrap: break-word;`) para evitar recorte horizontal de controles.
3. Implementa `container: editor-sidebar / inline-size` y `@container editor-sidebar (inline-size < 340px)` para reorganizar `.editor-rotation-buttons` a `2` columnas limpias.
4. En `@media (pointer: coarse)` eleva `--editor-target-size: 48px`, aplica `font-size: max(1rem, 1em)` a `.editor-select` y agrega `env(safe-area-inset-bottom, 0px)` en `.editor-footer`.
5. Define `#editorCanvasStage:focus-visible` con alto contraste (`outline: 3px solid ...; outline-offset: 4px;`) y la receta canónica `.visually-hidden:where(:not(:focus-within, :active))`.

### `CA-05` — Pipeline End-to-End Integrado (`M10 -> M11 -> M12 -> M13`) y Cierre v3.2
1. Un test automatizado E2E ejecuta el encadenamiento completo en JS real (`editor-escalas.js` + `editor-flujo.js` + `carrito-estado.js`): borrador $\rightarrow$ cambio de tarifa `21 x 29.7` $\rightarrow$ nudge por teclado $\rightarrow$ clamping $\rightarrow$ rotación `-90°` $\rightarrow$ geometría normalizada $\rightarrow$ confirmación en carrito $\rightarrow$ aumento `+` a `5` unidades sin duplicar previews Base64 $\rightarrow$ extracción `extraerArchivosV3Item` lista para Checkout Pro.
2. La suite completa `./mvnw.cmd test` finaliza con `0` fallos, `0` errores y `0` omitidos.

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Preservación M10–M12):** Ningún contrato previo de escala bloqueada, borrador, doble cara o persistencia `V6` puede degradarse.
* **RN-02 (Alcance de Eventos):** Atajos del lienzo solo escuchan sobre `#editorCanvasStage` para jamás bloquear la escritura normal en controles de formulario ni el foco por teclado del navegador.
* **RN-03 (Seguridad Visual):** Respeta `prefers-reduced-motion: reduce`, mantiene `ViewRenderingTest` (`node --check` sobre los 18 JS) en verde y cierra formalmente la v3.2 en `ROADMAP-MODULOS-MVP-V3.md`.
