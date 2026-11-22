# Walkthrough de Verificación — [M10] Motor Canvas Gelato, Escalas Bloqueadas por Tarifa y Rotación

**Módulo:** `M10` (`v3-10-editor-gelato-motor-canvas-escalas`)  
**Estado:** ✅ **Completado (TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR verificado — esperando aprobación para `M11`)**  
**Fecha:** `2026-11-21`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Motor Matemático Puro y Bloqueo de Escala (`CA-02`, `CA-03`, `CA-04`, `CA-06`)
- [**`editor-escalas.js`**](../../../src/main/resources/static/js/modulos/editor-escalas.js): nuevo módulo UMD reutilizable (`window.EditorEscalas` y export CommonJS para pruebas unitarias en Node.js) con:
  - `MOCKUPS_CONFIG` calibrado a `30 × 40 cm` en `REMERA_FRENTE` / `REMERA_ESPALDA` y `20 × 9.5 cm` en `TAZA`.
  - `parsearMedidaCm(medidaCmStr, areaW, areaH)` cubriendo las `10` tarifas oficiales de `V2__m02_insumos_tarifas_catalogo.sql` (Sublimación `8 x 8`, `10 x 10`, `21 x 14.8`, `21 x 29.7`, `2 hojas A4` y DTF `10 x 10`, `21 x 30`, `28 x 35`, `40 x 50`, `1m completo`), con acotamiento al área imprimible y fallback seguro `10 × 10`.
  - `calcularEscalaBloqueadaPorTarifa(...)` y `crearOpcionesBloqueoEscala(scaleLocked)` preservando relación de aspecto (`scaleX === scaleY`), bloqueando `lockScalingX`, `lockScalingY`, `lockUniScaling`, `lockSkewingX`, `lockSkewingY` y `lockScalingFlip`.
  - `CONTROLES_SOLO_ROTACION`: oculta los 8 tiradores de escala (`tl`, `tr`, `bl`, `br`, `ml`, `mr`, `mt`, `mb` en `false`) dejando activo únicamente `mtr: true`.
  - `limitarPosicionEnZona(...)`: calcula el *bounding box* rotado y acota `(left, top)` dentro de `zonaPx`.
  - `normalizarAngulo(...)`, `calcularDpiFisico(...)` y `clasificarCalidadDpi(...)`.

### Vista HTML, Estilos y Orquestación del Canvas (`CA-01`, `CA-05`)
- [**`editor-diseno.html`**](../../../src/main/resources/templates/tienda/editor-diseno.html):
  - Incorpora `#editorTarifaGroup` con `<select id="editorTarifaSelect">` (*"1. Tamaño de estampa"*) y `#editorDimensionesFisicasBadge`.
  - Elimina completamente el botón legado `#btnAjustar` (*"Ajustar al área"*).
  - Añade panel de rotación dedicado con `#btnCentrar`, `#btnRotarIzq` (`-90°`), `#btnRotarDer` (`+90°`), `#btnResetRotacion` (`0°`), slider nativo `<input type="range" id="inputAnguloRotacion" min="-180" max="180">` y `<output id="editorAnguloValor">`.
- [**`editor-diseno.css`**](../../../src/main/resources/static/css/editor-diseno.css): estilos para selector de tarifa, insignia dimensional, botones de rotación y `.editor-range-slider` siguiendo las guías `slider` y `brand-consistent-forms` de `modern-web-guidance` (pseudo-elementos WebKit/Firefox separados, `@supports not (opacity: progress(1, 0, 100))` e indicador `:focus-visible`).
- [**`editor-diseno.js`**](../../../src/main/resources/static/js/editor-diseno.js):
  - Carga tarifas activas desde `GET /api/publico/tarifas?tecnica=...` (con creación DOM segura), recalcula escala bloqueada y precio `#editorProductPrice` al cambiar la estampa elegida, acota `object:moving`/`object:rotating`, restaura escala en `object:scaling`, sincroniza ángulo con el slider y soporta respuestas `storageKey` + `nombreOriginal` de `M03` (refactor DRY `aplicarTarifaSeleccionadaAItem`).

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de la suite Maven tras el último refactor (`./mvnw.cmd test`):

```text
Tests run: 455, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 21.186 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| [`EditorDisenoGelatoM10Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM10Test.java) *(nuevo M10)* | `16` | ✅ 0 fallos | Vista `/editor` sin `#btnAjustar`, parseo parametrizado de las `10` tarifas + taza/fallback (`11` casos), escala proporcional bloqueada, ocultamiento `tl..mb`, *clamping* en zona, normalización `[-180, 180]`, cálculo DPI y contrato con `/api/publico/tarifas` + `storageKey`. |
| [`ViewRenderingTest`](../../../src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) *(regresión JS/HTML)* | `31` | ✅ 0 fallos | Render `200`, `lang="es"` + `<meta name="viewport">` en `7` rutas y `node --check` sobre los **`17`** scripts JS (incluidos `editor-escalas.js` y `editor-diseno.js`). |
| Resto de suites (`M01`–`M09` y legado) | `408` | ✅ 0 fallos | Cero regresiones en backend, seguridad, pricing y reportes (`455/455` en verde). |

---

## 3. Hallazgos Corrección TDD (Ciclo Red $\rightarrow$ Green)
* Durante la transición **RED $\rightarrow$ GREEN**, el test parametrizado `shouldParseMedidaCmAndClampToPrintableArea_whenOfficialTarifaProvided` detectó que una limpieza previa de multiplicador (`/^\d+\s*x\s+(?=\d)/i`) recortaba erróneamente la primera dimensión de pares simples como `'8 x 8'` o `'21 x 29.7'`. Se corrigió utilizando el patrón no ambiguo `/^(?:\d+\s*x\s+)?(\d+(?:[.,]\d+)?)\s*x\s*(\d+(?:[.,]\d+)?)/i`, pasando los 11 casos parametrizados inmediatamente.

---

## 4. Criterio de Aceptación y Stop Gate

| Criterio | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` Selector `"Tamaño de estampa"` y precio | ✅ | `#editorTarifaSelect`, `#editorDimensionesFisicasBadge`, `cargarTarifasEstampado()` |
| `CA-02` Motor `medidaCm` y escala uniforme | ✅ | `EditorEscalas.parsearMedidaCm` + `calcularEscalaBloqueadaPorTarifa` |
| `CA-03` Bloqueo total de resize manual | ✅ | `lockScalingX/Y`, `CONTROLES_SOLO_ROTACION`, sin `#btnAjustar` |
| `CA-04` Movimiento acotado al área imprimible | ✅ | `limitarPosicionEnZona` en `object:moving`, `object:rotating`, `object:modified` |
| `CA-05` Controles y slider de rotación | ✅ | `#btnRotarIzq`, `#btnRotarDer`, `#btnResetRotacion`, `#inputAnguloRotacion` |
| `CA-06` Cálculo DPI + subida `storageKey` (`M03`) | ✅ | `calcularDpiFisico` + `clasificarCalidadDpi` + `uploadData.storageKey` |

⏸️ **STOP GATE:** Módulo `M10` finalizado al 100%. En espera de confirmación explícita del usuario para iniciar el módulo **`M11` (`v3-11-flujo-catalogo-editor-carrito`)**.
