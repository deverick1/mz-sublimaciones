# Walkthrough de Verificación — [M11] Flujo Catálogo → Editor Gelato → Catálogo / Carrito

**Módulo:** `M11` (`v3-11-flujo-catalogo-editor-carrito`)  
**Estado:** ✅ **Completado (TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR verificado — esperando aprobación para `M12`)**  
**Fecha:** `2026-11-21`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Módulo Puro de Flujo y Geometría (`CA-01`, `CA-02`, `CA-03`, `CA-04`, `CA-05`)
- [**`editor-flujo.js`**](../../../src/main/resources/static/js/modulos/editor-flujo.js): módulo UMD (`window.EditorFlujo` y export CommonJS para Node.js) con:
  - `crearBorradorEditor(config)`: arma el borrador previo `mz_editor_draft` con `cantidad >= 1`, variantes, tarifa, notas y `origenUrl` (`/catalogo-personalizado` por defecto).
  - `validarDisenoParaGuardar(...)`: exige imagen en `FRENTE` y `ESPALDA` para `Frente + espalda`, o al menos una cara para remeras simples y `FRENTE` para tazas.
  - `calcularGeometriaNormalizada(...)`: convierte posición a porcentajes `[0..100]`, ángulo normalizado `[-180..180]`, dimensiones físicas en cm reales y `dpiCalculado`.
  - `sincronizarUnidadesConDisenoCompartido(item)` y `clonarUnidadSinPreviews(...)`: replican claves `archivoClave*`, geometría y DPI en todas las unidades al incrementar `+` o reducir `-`, conservando Base64 `preview*` solo en `unidades[0]` para evitar `QuotaExceededError`.
  - `confirmarBorradorEnCarrito(...)`: inserta nuevas prendas diseñadas o actualiza in-place al re-editar desde `/carrito` sin duplicar líneas.

### Modal de Producto, Doble Salida en Editor y Carrito (`CA-01`–`CA-06`)
- [**`modal-detalle-producto.html`**](../../../src/main/resources/templates/componentes/modal-detalle-producto.html) y [**`detalle-producto.js`**](../../../src/main/resources/static/js/modulos/detalle-producto.js):
  - Incorporan `#productCantidad` (`min="1" max="500" inputmode="numeric"`), etiquetan `#productSubmitBtn` como `"Diseñar prenda en el Editor"` para prendas `FISICO_PERSONALIZADO` y guardan el borrador en `sessionStorage` (`mz_editor_draft`) rumbo a `/editor?mode=draft&cara=FRENTE` sin ensuciar `mz_cart`. Prendas básicas (`FISICO_LISO`) y `DIGITAL_PACK` continúan agregándose directo al carrito.
- [**`editor-diseno.html`**](../../../src/main/resources/templates/tienda/editor-diseno.html), [**`editor-diseno.css`**](../../../src/main/resources/static/css/editor-diseno.css) y [**`editor-diseno.js`**](../../../src/main/resources/static/js/editor-diseno.js):
  - Reemplazan el pie anterior por la región de estado `#editorStatusMsg` (`role="status" aria-live="polite"`) y los dos botones explícitos **`#btnGuardarEIrAlCarrito`** (`"Guardar e Ir al Carrito"` $\rightarrow$ `/carrito`) y **`#btnGuardarYSeguir`** (`"Guardar y Seguir Comprando"` $\rightarrow$ `origenUrl || '/catalogo-personalizado'`).
  - Preservan ambas caras en memoria al alternar pestañas `FRENTE`/`ESPALDA`, bloquean doble envío durante la subida (`/api/publico/disenos/upload` o `/upload-doble-cara`), leen `{ storageKey, nombreOriginal, contentType, tamanoBytes }`, limpian el borrador e incorporan refactor DRY (`aplicarUploadRespuestaAWorkspace`).
- [**`carrito-estado.js`**](../../../src/main/resources/static/js/modulos/carrito-estado.js), [**`carrito.js`**](../../../src/main/resources/static/js/carrito.js), [**`carrito.html`**](../../../src/main/resources/templates/tienda/carrito.html), [**`catalogo.html`**](../../../src/main/resources/templates/tienda/catalogo.html) e [**`inicio.html`**](../../../src/main/resources/templates/tienda/inicio.html):
  - Sincronizan el diseño compartido al añadir ítems y al pulsar `+`/`-` en `/carrito` (disparando recálculo $Q_{\text{sub}}$ contra `/api/publico/carrito/cotizar`), muestran la medida de estampa (`medidaCm`), restringen `"Editar diseño"` a prendas personalizables y ofrecen retorno explícito a `/catalogo-personalizado` y `/catalogo-general`.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de la suite Maven tras el último refactor (`./mvnw.cmd test`):

```text
Tests run: 470, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 23.504 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| [`EditorDisenoGelatoM11Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM11Test.java) *(nuevo M11)* | `14` | ✅ 0 fallos | Doble salida `/editor`, `#productCantidad`, enlaces `/catalogo-personalizado` y `/catalogo-general`, ciclo borrador/re-edición in-place, validación 1 y 2 caras (`8` casos), clonado compartido sin bloat Base64, geometría normalizada y contratos estáticos JS. |
| [`EditorDisenoGelatoM10Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM10Test.java) | `16` | ✅ 0 fallos | Escalas bloqueadas, rotación y contrato `/api/publico/tarifas` sin regresiones. |
| [`CartStorageQuotaTest`](../../../src/test/java/com/analista/mzsublimaciones/CartStorageQuotaTest.java) | `2` | ✅ 0 fallos | Persistencia segura ante `QuotaExceededError` con `carrito-estado.js` aislado. |
| [`ViewRenderingTest`](../../../src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) | `32` | ✅ 0 fallos | Render `200`, `lang="es"` + `<meta name="viewport">` y `node --check` sobre los **`18`** módulos JS bajo `static/js/`. |
| Resto de suites (`M01`–`M09` y legado) | `406` | ✅ 0 fallos | Cero regresiones globales (`470/470` en verde). |

---

## 3. Criterio de Aceptación y Stop Gate

| Criterio | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` Borrador `mz_editor_draft` y `#productCantidad` | ✅ | `modal-detalle-producto.html` + `detalle-producto.js` + `EditorFlujo.crearBorradorEditor` |
| `CA-02` Pestañas no destructivas y validación 1/2 caras | ✅ | `sideWorkspaces` en `editor-diseno.js` + `EditorFlujo.validarDisenoParaGuardar` |
| `CA-03` Doble salida (`Ir al Carrito` / `Seguir Comprando`) | ✅ | `#btnGuardarEIrAlCarrito` + `#btnGuardarYSeguir` + upload `M03` |
| `CA-04` Geometría normalizada `[0..100%]`, ángulo, cm, DPI | ✅ | `EditorFlujo.calcularGeometriaNormalizada` |
| `CA-05` Ajuste `+`/`-` compartiendo diseño y $Q_{\text{sub}}$ | ✅ | `carrito.js` + `carrito-estado.js` + `sincronizarUnidadesConDisenoCompartido` |
| `CA-06` UI `/carrito` + retorno a ambos catálogos | ✅ | `carrito.html` (`/catalogo-personalizado`, `/catalogo-general`) + `carrito.js` |

⏸️ **STOP GATE:** Módulo `M11` finalizado al 100%. En espera de confirmación explícita del usuario para iniciar el módulo **`M12` (`v3-12-persistencia-posicion-taller-v6`)**.
