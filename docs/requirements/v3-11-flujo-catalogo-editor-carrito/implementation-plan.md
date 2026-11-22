# Plan de Implementación Técnica — [M11] Flujo Catálogo → Editor Gelato → Catálogo / Carrito

**Módulo:** `M11` (`v3-11-flujo-catalogo-editor-carrito`)  
**Estado Actual:** 🔄 En ejecución modular controlada (ATDD $\rightarrow$ TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR)  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M11)

| Área Auditada | Estado Actual | Brecha a Resolver en `M11` |
| :--- | :--- | :--- |
| **Entrada al Editor desde Modal** | `detalle-producto.js` agrega ítems sin diseñar a `mz_cart` antes de abrir `/editor` y fija `cantidad: 1` sin input en el modal. | Añadir `#productCantidad`, guardar borrador limpio en `sessionStorage` (`mz_editor_draft`) y navegar a `/editor?mode=draft&cara=FRENTE`. |
| **Edición de 2 caras y Doble Salida** | Cambiar de pestaña dispara `confirm()` y resetea el lienzo si no se guardó; solo existe un botón genérico `"Guardar diseño actual"`. | Preservar estado en `sideWorkspaces` (`FRENTE`/`ESPALDA`), implementar validación 1/2 caras, añadir `#btnGuardarEIrAlCarrito` ($\rightarrow$ `/carrito`) y `#btnGuardarYSeguir` ($\rightarrow$ `origenUrl \|\| '/catalogo-personalizado'`). |
| **Cantidades `+` / `-` compartiendo diseño** | `carrito.js` `updateQuantity` crea unidades vacías `{ archivoClave: null }` al subir `cantidad > 1`. | Sincronizar con `sincronizarUnidadesConDisenoCompartido(item)` clonando claves y geometría sin copiar Base64 `preview*`. |
| **Navegación de Carrito** | Enlaces genéricos apuntan a `/tienda`. | Mostrar enlaces claros a `/catalogo-personalizado` y `/catalogo-general` e insignia de tamaño (`medidaCm`). |

---

## 2. Diagrama de Flujo de Estados y Persistencia (`sequenceDiagram`)

```mermaid
sequenceDiagram
    actor Cliente
    participant Modal as Modal Producto (detalle-producto.js)
    participant Session as sessionStorage (mz_editor_draft)
    participant Editor as Editor Gelato (editor-diseno.js)
    participant API as DisenoUpload & Cotizar API
    participant Cart as localStorage (mz_cart) / Carrito

    Cliente->>Modal: Selecciona variantes, técnica, estampa y Cantidad
    Cliente->>Modal: Clic "Diseñar prenda en el Editor"
    Modal->>Session: Guarda borrador mz_editor_draft
    Modal->>Editor: Navega a /editor?mode=draft&cara=FRENTE
    Cliente->>Editor: Sube PNG/JPG, elige Tamaño, mueve y rota
    alt Clic "Guardar y Seguir Comprando"
        Editor->>API: POST /api/publico/disenos/upload(-doble-cara)
        API-->>Editor: { storageKey, nombreOriginal, contentType, tamanoBytes }
        Editor->>Cart: Inserta prenda finalizada y borra borrador
        Editor->>Cliente: Redirige a /catalogo-personalizado (o origen)
    else Clic "Guardar e Ir al Carrito"
        Editor->>API: POST /api/publico/disenos/upload(-doble-cara)
        API-->>Editor: { storageKey, nombreOriginal, contentType, tamanoBytes }
        Editor->>Cart: Inserta prenda finalizada y borra borrador
        Editor->>Cart: Redirige a /carrito
    end
    Cliente->>Cart: Ajusta cantidad (+/-) con el mismo diseño
    Cart->>API: POST /api/publico/carrito/cotizar (recalcula Q_sub)
```

---

## 3. Plan Detallado por Fases TDD

1. **Fase 1 — TDD RED:** Crear [`EditorDisenoGelatoM11Test.java`](../../../src/test/java/com/analista/mzsublimaciones/EditorDisenoGelatoM11Test.java) con pruebas MockMvc, Node.js AAA sobre `editor-flujo.js` y contratos estáticos de flujo; ejecutar `./mvnw.cmd test -Dtest=EditorDisenoGelatoM11Test` y comprobar fallo RED esperado.
2. **Fase 2 — TDD GREEN:**
   - Crear [`src/main/resources/static/js/modulos/editor-flujo.js`](../../../src/main/resources/static/js/modulos/editor-flujo.js).
   - Actualizar [`modal-detalle-producto.html`](../../../src/main/resources/templates/componentes/modal-detalle-producto.html), [`editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html), [`catalogo.html`](../../../src/main/resources/templates/tienda/catalogo.html), [`carrito.html`](../../../src/main/resources/templates/tienda/carrito.html) e [`inicio.html`](../../../src/main/resources/templates/tienda/inicio.html).
   - Actualizar [`editor-diseno.css`](../../../src/main/resources/static/css/editor-diseno.css), [`detalle-producto.js`](../../../src/main/resources/static/js/modulos/detalle-producto.js), [`editor-diseno.js`](../../../src/main/resources/static/js/editor-diseno.js), [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js) y [`carrito.js`](../../../src/main/resources/static/js/carrito.js).
3. **Fase 3 — TDD REFACTOR & Cierre M11:** Revalidar `EditorDisenoGelatoM11Test`, `EditorDisenoGelatoM10Test`, `CartStorageQuotaTest`, `ViewRenderingTest` y `./mvnw.cmd test` completo, redactar `walkthrough.md`, actualizar [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) y **detenerse en STOP GATE** antes de `M12`.
