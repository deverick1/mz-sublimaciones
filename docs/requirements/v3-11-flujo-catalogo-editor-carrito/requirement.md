# Requerimiento de Negocio — [M11] Flujo Catálogo → Editor Gelato → Catálogo / Carrito y Cantidades `+`/`-`

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M11` |
| **Module Slug** | `v3-11-flujo-catalogo-editor-carrito` |
| **Guía Maestra** | [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Dependencias** | `M03` (Precios & Upload privado), `M10` (`✅ Completado`) |
| **Esquema DB** | Sin cambios de esquema (la persistencia en SQL `V6` pertenece a `M12`). |

---

## 2. Historias de Usuario

1. **HU-01 — Como Cliente de la tienda online,**  
   **necesito** configurar técnica, color, talle, tamaño de estampa y cantidad inicial en el modal del producto personalizado y pasar al editor visual mediante un borrador temporal (`mz_editor_draft`),  
   **para** no dejar ítems incompletos dentro del carrito si cancelo o abandono la edición antes de confirmar mi diseño.

2. **HU-02 — Como Cliente dentro del Editor Online (`/editor`),**  
   **necesito** alternar libremente entre las pestañas `Frente` y `Espalda` sin perder lo cargado en memoria y disponer de dos botones claros al terminar: **"Guardar e Ir al Carrito"** y **"Guardar y Seguir Comprando"**,  
   **para** subir mi diseño al servidor, agregar la prenda terminada al carrito y poder volver al catálogo (por ejemplo, para sumar prendas lisas o personalizar otra prenda) o revisar mi carrito directamente.

3. **HU-03 — Como Cliente dentro del Carrito (`/carrito`),**  
   **necesito** incrementar (`+`) o decrementar (`-`) la cantidad de una prenda personalizada conservando ese mismo diseño en todas las unidades y recalculando la escala $Q_{\text{sub}}$ desde el servidor,  
   **para** ajustar cantidades sin saturar `localStorage` ni tener que volver a diseñar cada unidad adicional.

---

## 3. Criterios de Aceptación

### `CA-01` — Borrador Previo desde Modal de Producto (`mz_editor_draft`)
1. [`modal-detalle-producto.html`](../../../src/main/resources/templates/componentes/modal-detalle-producto.html) incorpora `#productCantidad` (`<input type="number" min="1" max="500" step="1" value="1" inputmode="numeric">`) y etiqueta clara `"Diseñar prenda en el Editor"` en `#productSubmitBtn` para prendas personalizables.
2. En [`detalle-producto.js`](../../../src/main/resources/static/js/modulos/detalle-producto.js), los artículos `FISICO_PERSONALIZADO` (cuando no se adjunta archivo directo en el modal) persisten el borrador en `sessionStorage` bajo `mz_editor_draft` (incluyendo `cantidad`, `tarifaEstampadoId`, `tecnica`, variantes y `origenUrl`) y redirigen a `/editor?mode=draft&cara=FRENTE` **sin** modificar `mz_cart`.
3. Artículos `FISICO_LISO`, `DIGITAL_PACK` o cargas directas con archivo en el modal continúan agregándose directamente a `mz_cart` y redirigiendo a `/carrito`.

### `CA-02` — Pestañas `FRENTE` / `ESPALDA` No Destructivas y Validación de Caras
1. El cambio entre `FRENTE` y `ESPALDA` en [`editor-diseno.js`](../../../src/main/resources/static/js/editor-diseno.js) captura en memoria (`sideWorkspaces`) la imagen local (`file`/`dataUrl`), `preview`, `transform`, `geometria` y `dpi` de la cara activa sin descartar cambios.
2. `EditorFlujo.validarDisenoParaGuardar(...)` exige ambas caras (`FRENTE` y `ESPALDA`) cuando `esRemera && requiereDosCaras` (`Frente + espalda`), o al menos una cara en remeras simples / `FRENTE` en tazas.

### `CA-03` — Doble Salida en Editor y Subida a Storage Privado (`M03`)
1. [`editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html) expone en `.editor-footer`:
   - `#editorStatusMsg` (`role="status" aria-live="polite"`) para mensajes de validación/estado.
   - `#btnGuardarEIrAlCarrito` (`"Guardar e Ir al Carrito"`): guarda y redirige a `/carrito`.
   - `#btnGuardarYSeguir` (`"Guardar y Seguir Comprando"`): guarda y redirige a `item.origenUrl || '/catalogo-personalizado'`.
2. Durante la subida (`POST /api/publico/disenos/upload` o `/upload-doble-cara`), ambos botones quedan deshabilitados para evitar envíos duplicados, se leen `{ storageKey, nombreOriginal, contentType, tamanoBytes }`, se ejecuta `confirmarBorradorEnCarrito(...)` y se limpia `mz_editor_draft` (en modo edición `?item=<cartItemId>` reemplaza el ítem en su posición original dentro de `mz_cart`).

### `CA-04` — Captura de Geometría Normalizada por Cara
1. [`editor-flujo.js`](../../../src/main/resources/static/js/modulos/editor-flujo.js) provee `calcularGeometriaNormalizada(...)` devolviendo `{ posXPct, posYPct, anguloGrados, anchoCm, altoCm, dpiCalculado }` con coordenadas acotadas en `[0, 100]` y ángulos normalizados en `[-180, 180]`.
2. Cada unidad guardada preserva `transformData*`, `geometria*`, `dpi*` y metadatos `contentType*` / `tamanoBytes*` listos para `M12`.

### `CA-05` — Control de Cantidades `+` / `-` Compartiendo Diseño sin Bloat de Cuota
1. [`editor-flujo.js`](../../../src/main/resources/static/js/modulos/editor-flujo.js) implementa `sincronizarUnidadesConDisenoCompartido(item)`, clonando claves (`archivoClave*`), geometría, transform y DPI de `unidades[0]` hacia `unidades[0..cantidad-1]` mientras omite los Data URLs `preview*` a partir de `unidades[1]` para prevenir `QuotaExceededError`.
2. En [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js) y [`carrito.js`](../../../src/main/resources/static/js/carrito.js), pulsar `+` o `-` actualiza `cantidad`, sincroniza `item.unidades` compartiendo el mismo diseño, guarda en `mz_cart` y dispara `cotizarEnServidor(items)` para recalcular tramos $Q_{\text{sub}}$.

### `CA-06` — Visualización en `/carrito` y Navegación de Retorno al Catálogo
1. Cada tarjeta personalizada en [`carrito.js`](../../../src/main/resources/static/js/carrito.js) muestra su miniatura compuesta, la técnica y tamaño de estampa (`medidaCm`), insignias de caras (`FRENTE OK`, `ESPALDA OK`, `DISEÑO OK`) y enlace `"Editar diseño"` (`/editor?item=...&cara=FRENTE`) exclusivamente en ítems personalizables.
2. [`carrito.html`](../../../src/main/resources/templates/tienda/carrito.html) incluye enlaces explícitos a `/catalogo-personalizado` (`"+ Diseñar otra prenda"`) y `/catalogo-general` (`"Ver prendas lisas y catálogo general"`).

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Compatibilidad con `CartStorageQuotaTest`):** [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js) debe funcionar correctamente incluso cuando `window.EditorFlujo` no esté cargado (como en entornos aislados de prueba).
* **RN-02 (Rutas Reales de Catálogo):** No existe `/catalogo` en `HomeController`; toda navegación de retorno usa `item.origenUrl` con respaldo a `/catalogo-personalizado` y acceso explícito a `/catalogo-general`.
* **RN-03 (Preservación M10):** Se mantienen todos los controles, IDs y reglas de bloqueo de escala del módulo `M10` (`EditorDisenoGelatoM10Test`).
* **RN-04 (Stop Gate M11 -> M12):** No se altera Java backend ni Flyway en `M11`.
