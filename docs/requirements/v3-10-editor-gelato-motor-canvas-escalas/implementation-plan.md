# Plan de Implementación Técnica — [M10] Motor Canvas Gelato, Escalas Bloqueadas por Tarifa y Rotación

**Módulo:** `M10` (`v3-10-editor-gelato-motor-canvas-escalas`)  
**Estado Actual:** 🔄 En ejecución modular controlada (ATDD $\rightarrow$ TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR)  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M10)

| Área Auditada | Estado Actual | Brecha a Resolver en `M10` |
| :--- | :--- | :--- |
| **Selector `"Tamaño de estampa"`** | `editor-diseno.html` y `editor-diseno.js` no cargan ni permiten cambiar `TarifaEstampado` dentro del editor. | Añadir `#editorTarifaSelect` y `#editorDimensionesFisicasBadge` alimentados desde `GET /api/publico/tarifas`. |
| **Bloqueo de escala manual** | Fabric.js permite estirar libremente con tiradores de esquina (`scaleX/Y`), existe botón `#btnAjustar`. | Crear módulo UMD `editor-escalas.js`, bloquear `lockScalingX/Y/Uni/Flip/Skewing`, ocultar los 8 tiradores (`tl..mb: false`, solo `mtr: true`) y eliminar `#btnAjustar`. |
| **Movimiento y rotación** | No existe *clamping* de posición al arrastrar ni controles dedicados de rotación en barra lateral. | Acotar `object:moving` con `limitarPosicionEnZona(...)`, añadir `#btnRotarIzq`, `#btnRotarDer`, `#btnResetRotacion` y `<input type="range" id="inputAnguloRotacion">` sincronizado con `object:rotating`. |
| **Respuesta de subida `M03`** | `editor-diseno.js` lee `uploadData.clave` / `uploadData.nombre` (legado). | Leer `uploadData.storageKey || uploadData.clave` y `uploadData.nombreOriginal || uploadData.nombre`. |

---

## 2. Diagrama de Flujo del Motor de Escala Bloqueada (`flowchart TD`)

```mermaid
flowchart TD
    A["Seleccion en #editorTarifaSelect o Carga de Imagen"] --> B["parsearMedidaCm(tarifa.medidaCm, areaW, areaH)"]
    B --> C["Calcular boxWpx, boxHpx proporcional al area imprimible"]
    C --> D["scaleLocked = min(boxWpx / imgW, boxHpx / imgH)"]
    D --> E["Aplicar lockScalingX/Y + CONTROLES_SOLO_ROTACION (mtr: true)"]
    E --> F["limitarPosicionEnZona(left, top, scaledW, scaledH, angle, zonaPx)"]
    F --> G["Recalcular DPI fisico -> #qualityBadge y precio -> #editorProductPrice"]
```

---

## 3. Plan Detallado por Fases TDD

1. **Fase 1 — TDD RED:** Crear [`EditorDisenoGelatoM10Test.java`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM10Test.java) con pruebas MockMvc y pruebas Node.js AAA sobre `editor-escalas.js` y contrato de `editor-diseno.js`; ejecutar `./mvnw.cmd test -Dtest=EditorDisenoGelatoM10Test` y verificar fallo RED esperado.
2. **Fase 2 — TDD GREEN:**
   - Crear [`src/main/resources/static/js/modulos/editor-escalas.js`](../../../src/main/resources/static/js/modulos/editor-escalas.js) (módulo UMD sin dependencias DOM).
   - Actualizar [`src/main/resources/templates/tienda/editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html) (`#editorTarifaSelect`, `#editorDimensionesFisicasBadge`, `#btnRotarIzq`, `#btnRotarDer`, `#btnResetRotacion`, `#inputAnguloRotacion`, eliminación de `#btnAjustar` e inclusión de `editor-escalas.js`).
   - Actualizar [`src/main/resources/static/css/editor-diseno.css`](../../../src/main/resources/static/css/editor-diseno.css) aplicando guías `modern-web-guidance` (`slider`, `brand-consistent-forms`).
   - Actualizar [`src/main/resources/static/js/editor-diseno.js`](../../../src/main/resources/static/js/editor-diseno.js) conectando el motor `EditorEscalas`, eventos de Fabric.js y `/api/publico/tarifas`.
3. **Fase 3 — TDD REFACTOR & Cierre M10:** Revalidar `EditorDisenoGelatoM10Test` y correr `./mvnw.cmd test` completo (incluyendo `ViewRenderingTest` sobre los 17 scripts `.js`), redactar `walkthrough.md`, actualizar [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) y **detenerse en STOP GATE** antes de `M11`.
