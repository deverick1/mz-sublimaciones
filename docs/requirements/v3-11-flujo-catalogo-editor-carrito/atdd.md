# Especificación ATDD y Contratos de Prueba — [M11] Flujo Catálogo → Editor Gelato → Catálogo / Carrito

**Módulo:** `M11` (`v3-11-flujo-catalogo-editor-carrito`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M11] Flujo integral Catálogo -> Borrador Editor -> Doble Salida (Catálogo/Carrito) -> Cantidades +/- en Carrito
  Como Cliente de MZ Sublimaciones
  Quiero diseñar mi prenda en el editor desde un borrador, elegir volver al catálogo o ir al carrito, y ajustar cantidades con el mismo diseño
  Para comprar prendas personalizadas y básicas lisas en un mismo pedido sin perder mi diseño

  # ============================================================================
  # BLOQUE A: VISTAS Y CONTROLES DE DOBLE SALIDA / CANTIDAD / CATÁLOGO
  # ============================================================================

  @happy-path @ui @render
  Escenario: /editor expone botones duales de guardado y área accesible de estado
    Cuando se solicita GET "/editor"
    Entonces responde 200 OK
    Y contiene "#btnGuardarEIrAlCarrito", "#btnGuardarYSeguir", "#editorStatusMsg" y el script "js/modulos/editor-flujo.js"

  @ui @catalogo @carrito
  Escenario: Modal de producto incluye cantidad inicial y carrito ofrece retorno a ambos catálogos
    Cuando se solicita GET "/catalogo-personalizado" y GET "/carrito"
    Entonces "/catalogo-personalizado" contiene "#productCantidad" y "js/modulos/editor-flujo.js"
    Y "/carrito" contiene enlaces a "/catalogo-personalizado" y "/catalogo-general" junto a "js/modulos/editor-flujo.js"

  # ============================================================================
  # BLOQUE B: BORRADOR, VALIDACIÓN 1/2 CARAS Y COMMIT EN CARRITO
  # ============================================================================

  @flujo @borrador @re-edicion
  Escenario: Guardar desde borrador inserta en carrito y re-editar reemplaza el mismo ítem in-place
    Dado un borrador creado por EditorFlujo.crearBorradorEditor con cantidad 2 y origenUrl "/catalogo-personalizado"
    Cuando el cliente confirma el diseño desde el editor en modo borrador
    Entonces confirmarBorradorEnCarrito devuelve 1 ítem con 2 unidades compartiendo archivoClaveFrente
    Y solo unidades[0] conserva previewFrente mientras unidades[1] omite Base64 pesado
    Cuando el mismo cliente re-abre /editor?item=<cartItemId> y guarda un nuevo archivo
    Entonces confirmarBorradorEnCarrito actualiza el ítem en su posición sin duplicar líneas en el carrito

  @validacion @caras
  Esquema del escenario: Validación de caras obligatorias según tipo de estampa
    Dado una prenda con esRemera=<esRemera> y requiereDosCaras=<dosCaras>
    Cuando el workspace tiene frente=<hasFrente> y espalda=<hasEspalda>
    Entonces validarDisenoParaGuardar devuelve valido=<valido> y caraFaltante="<faltante>"

    Ejemplos:
      | esRemera | dosCaras | hasFrente | hasEspalda | valido | faltante |
      | true     | false    | true      | false      | true   |          |
      | true     | false    | false     | true       | true   |          |
      | true     | false    | false     | false      | false  | FRENTE   |
      | true     | true     | true      | true       | true   |          |
      | true     | true     | true      | false      | false  | ESPALDA  |
      | true     | true     | false     | true       | false  | FRENTE   |

  # ============================================================================
  # BLOQUE C: CANTIDADES + / - Y GEOMETRÍA NORMALIZADA
  # ============================================================================

  @carrito @cantidad @geometria
  Escenario: Incrementar o reducir cantidad clona diseño compartido y calcularGeometriaNormalizada devuelve porcentajes exactos
    Dado un ítem con cantidad 1 diseñado con Frente, Espalda y geometriaFrente
    Cuando sincronizarUnidadesConDisenoCompartido aumenta cantidad a 4 y luego la reduce a 2
    Entonces todas las unidades activas heredan archivoClaveFrente, archivoClaveEspalda, geometriaFrente y dpiFrente
    Y ninguna unidad extra copia el string Base64 de previewFrente
    Y calcularGeometriaNormalizada centra (50%, 50%), normaliza 270° a -90° y calcula cm reales correctamente
```

---

## 2. Matriz de Trazabilidad ATDD $\rightarrow$ TDD (AAA)

| Suite de Prueba | Escenario ATDD Cubierto | Nombre Semántico del Test (`should..._when...`) |
| :--- | :--- | :--- |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Bloque A (`CA-03`) | `shouldRenderDualExitSaveButtonsAndStatusRegion_whenEditorPageRequested()` |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Bloque A (`CA-01`, `CA-06`) | `shouldRenderInitialQuantityInputAndCatalogNavigationLinks_whenCatalogAndCartRequested()` |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Bloque B (`CA-01`, `CA-03`) | `shouldCommitDraftIntoCartAndUpdateInPlaceOnReEdit_whenSavingFromEditor()` |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Bloque B (`CA-02`) | `shouldValidateSingleAndDoubleSideRequirements_whenSavingDesign()` *(Parametrizado 6 casos)* |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Bloque C (`CA-05`) | `shouldCloneSharedDesignAcrossUnitsWithoutPreviewBloat_whenQuantityChanges()` |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Bloque C (`CA-04`) | `shouldComputeNormalizedGeometryWithinZeroToHundredPercent_whenCalculatingPrintCoordinates()` |
| **`EditorDisenoGelatoM11Test`** *(nuevo M11)* | Integración JS (`CA-01`–`CA-06`) | `shouldWireDraftSessionDualExitAndSharedQuantityInScripts_whenStaticContractsChecked()` |
| **`CartStorageQuotaTest`** *(regresión existente)* | Protege `localStorage` | Sin regresiones de cuota en `carrito-estado.js` |

---

## 3. Contratos Técnicos y de Interfaz (`window.EditorFlujo`)

```javascript
EditorFlujo = {
  DRAFT_STORAGE_KEY: 'mz_editor_draft',
  DEFAULT_CATALOG_URL: '/catalogo-personalizado',
  calcularGeometriaNormalizada({ left, top, scaledW, scaledH, angle, zonaPx, cmAncho, cmAlto, dpi }): {
    posXPct, posYPct, anguloGrados, anchoCm, altoCm, dpiCalculado
  },
  clonarUnidadSinPreviews(baseUnit): UnidadSinBase64,
  sincronizarUnidadesConDisenoCompartido(item): Unidad[],
  crearBorradorEditor(config): DraftItem,
  validarDisenoParaGuardar({ esRemera, requiereDosCaras, sideWorkspaces }): {
    valido, caraFaltante, mensaje
  },
  confirmarBorradorEnCarrito(cartItems, item, sideWorkspaces, { esRemera, isEditMode }): CartItem[]
}
```
