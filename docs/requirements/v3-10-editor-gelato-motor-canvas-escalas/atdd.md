# Especificación ATDD y Contratos de Prueba — [M10] Motor Canvas Gelato, Escalas Bloqueadas por Tarifa y Rotación

**Módulo:** `M10` (`v3-10-editor-gelato-motor-canvas-escalas`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M10] Motor Canvas estilo Gelato con escala bloqueada por tamaño de estampa, movimiento acotado y rotación
  Como Cliente de MZ Sublimaciones
  Quiero elegir el tamaño de estampa desde la barra lateral del editor y solo poder mover y rotar mi imagen sobre la prenda
  Para visualizar fielmente la proporción física real de la impresión antes de agregarla al carrito

  # ============================================================================
  # BLOQUE A: VISTA DEL EDITOR Y ELIMINACIÓN DE AJUSTE LIBRE
  # ============================================================================

  @happy-path @ui @render
  Escenario: La vista /editor renderiza selector de tamaño de estampa y controles de rotación sin botón de ajuste manual
    Dado un navegador accediendo a la vista del editor
    Cuando solicita GET "/editor"
    Entonces responde 200 OK
    Y contiene el selector "#editorTarifaSelect" y la insignia "#editorDimensionesFisicasBadge"
    Y contiene los controles de rotación "#btnRotarIzq", "#btnRotarDer", "#btnResetRotacion", "#inputAnguloRotacion" y "#editorAnguloValor"
    Y incluye el script "js/modulos/editor-escalas.js"
    Y NO existe el botón legado "#btnAjustar"

  # ============================================================================
  # BLOQUE B: PARSEO DE LAS 10 TARIFAS OFICIALES Y ESCALA PROPORCIONAL BLOQUEADA
  # ============================================================================

  @motor @tarifas @escalas
  Esquema del escenario: Parseo exacto de medidaCm y acotamiento al área imprimible de la prenda
    Dado un área imprimible física de <areaAncho> cm por <areaAlto> cm
    Cuando EditorEscalas.parsearMedidaCm procesa "<medidaCm>"
    Entonces devuelve ancho objetivo <esperadoAncho> cm y alto objetivo <esperadoAlto> cm

    Ejemplos:
      | medidaCm     | areaAncho | areaAlto | esperadoAncho | esperadoAlto |
      | 8 x 8        | 30        | 40       | 8             | 8            |
      | 10 x 10      | 30        | 40       | 10            | 10           |
      | 21 x 14.8    | 30        | 40       | 21            | 14.8         |
      | 21 x 29.7    | 30        | 40       | 21            | 29.7         |
      | 2 hojas A4   | 30        | 40       | 21            | 29.7         |
      | 21 x 30      | 30        | 40       | 21            | 30           |
      | 28 x 35      | 30        | 40       | 28            | 35           |
      | 40 x 50      | 30        | 40       | 30            | 40           |
      | 1m completo  | 30        | 40       | 30            | 40           |
      |              | 30        | 40       | 10            | 10           |

  @motor @bloqueo-escala
  Escenario: La imagen cargada adopta escala proporcional estricta según tarifa y oculta todos los tiradores de escala
    Dado una imagen subida de 2000 x 1000 px sobre un mockup de remera frente (30 x 40 cm)
    Cuando se calcula la escala bloqueada para "8 x 8", "10 x 10" y "21 x 29.7"
    Entonces la escala de "8 x 8" es menor que la de "10 x 10" y esta menor que "21 x 29.7"
    Y crearOpcionesBloqueoEscala mantiene scaleX === scaleY con lockScalingX, lockScalingY, lockUniScaling, lockSkewingX, lockSkewingY y lockScalingFlip en true
    Y CONTROLES_SOLO_ROTACION mantiene únicamente "mtr: true" y los 8 tiradores de escala en false
    Y isDobleCaraTarifa devuelve true para "Frente + espalda" y false para "Hoja A4 completa"

  # ============================================================================
  # BLOQUE C: CLAMPING DE MOVIMIENTO, NORMALIZACIÓN DE ROTACIÓN Y DPI
  # ============================================================================

  @motor @clamping @rotacion
  Escenario: El movimiento queda acotado al área imprimible y los ángulos se normalizan en [-180, 180]
    Dado un objeto con dimensiones escaladas dentro del área imprimible de la remera
    Cuando se intenta arrastrar más allá de los bordes izquierdo, derecho, superior o inferior
    Entonces limitarPosicionEnZona acota left y top dentro del rectángulo imprimible
    Y normalizarAngulo transforma -270 en 90, 270 en -90, 360 en 0 y conserva -180 y 180

  @motor @dpi @contrato-api
  Escenario: Cálculo físico de DPI y enlace de editor-diseno.js con GET /api/publico/tarifas
    Dado una imagen de ancho original conocido impresa dentro del área de 30 cm
    Cuando calcularDpiFisico y clasificarCalidadDpi evalúan resoluciones baja, buena y excelente
    Entonces devuelven clases "baja" (<120 DPI), "buena" (120-249 DPI) y "excelente" (>=250 DPI)
    Y editor-diseno.js invoca "/api/publico/tarifas" y utiliza EditorEscalas sin referenciar "btnAjustar"
```

---

## 2. Matriz de Trazabilidad ATDD $\rightarrow$ TDD (AAA)

| Suite de Prueba | Escenario ATDD Cubierto | Nombre Semántico del Test (`should..._when...`) |
| :--- | :--- | :--- |
| **`EditorDisenoGelatoM10Test`** *(nuevo M10)* | Bloque A (`CA-01`, `CA-03`, `CA-05`) | `shouldRenderGelatoControlsWithoutManualAdjustButton_whenEditorPageRequested()` |
| **`EditorDisenoGelatoM10Test`** *(nuevo M10)* | Bloque B (`CA-02`) | `shouldParseMedidaCmAndClampToPrintableArea_whenOfficialTarifaProvided()` *(Parametrizado 10 casos)* |
| **`EditorDisenoGelatoM10Test`** *(nuevo M10)* | Bloque B (`CA-02`, `CA-03`) | `shouldComputeProportionalLockedScaleAndHideResizeHandles_whenImageLoadedForDifferentTarifas()` |
| **`EditorDisenoGelatoM10Test`** *(nuevo M10)* | Bloque C (`CA-04`, `CA-05`) | `shouldClampPositionInsidePrintableZoneAndNormalizeAngles_whenMovingOrRotating()` |
| **`EditorDisenoGelatoM10Test`** *(nuevo M10)* | Bloque C (`CA-06`) | `shouldCalculatePhysicalDpiAndClassifyQuality_whenDimensionsKnown()` |
| **`EditorDisenoGelatoM10Test`** *(nuevo M10)* | Bloque C (`CA-01`, `CA-03`, `CA-06`) | `shouldReferenceTarifasEndpointAndLockScalingInEditorScript_whenStaticContractChecked()` |
| **`ViewRenderingTest`** *(regresión existente)* | Integridad sintaxis JS + Thymeleaf | `shouldPassJavaScriptSyntaxCheck_whenStaticModuleIsValidated()` *(descubre automáticamente los 17 `.js`)* |

---

## 3. Contratos Técnicos y de Interfaz

### 3.1. Consumo de API Existente (`TarifaEstampadoController`)
```http
GET /api/publico/tarifas?tecnica=SUBLIMACION
```
Respuesta `TarifaPublicaDto[]`:
```json
[
  {
    "id": 1,
    "tecnica": "SUBLIMACION",
    "nombreEstampa": "Logo bolsillo",
    "medidaCm": "8 x 8",
    "entranPorMetro": null,
    "precioTramo1": 11000.00,
    "precioTramo2": 9500.00,
    "precioTramo3": 9000.00
  }
]
```

### 3.2. Contrato del Módulo Puro `window.EditorEscalas` (`js/modulos/editor-escalas.js`)
```javascript
EditorEscalas = {
  LOGICAL_CANVAS_SIZE: 500,
  MOCKUP_BASE_SIZE: 1024,
  MOCKUP_SCALE: 500 / 1024,
  MOCKUPS_CONFIG: { TAZA, REMERA_FRENTE, REMERA_ESPALDA },
  CONTROLES_SOLO_ROTACION: { tl: false, tr: false, bl: false, br: false, ml: false, mr: false, mt: false, mb: false, mtr: true },
  isDobleCaraTarifa(tarifa): boolean,
  parsearMedidaCm(medidaCmStr, areaAnchoCm, areaAltoCm): { anchoCm, altoCm },
  calcularEscalaBloqueadaPorTarifa(imgW, imgH, tarifa, configZona, mockupScale?): { scaleLocked, boxWpx, boxHpx, anchoObjetivoCm, altoObjetivoCm },
  crearOpcionesBloqueoEscala(scaleLocked): FabricObjectOptions,
  limitarPosicionEnZona(left, top, scaledW, scaledH, angleDeg, zonaPx): { left, top },
  normalizarAngulo(angulo): number,
  calcularDpiFisico(originalW, scaledW, zonaWpx, areaAnchoCm): number,
  clasificarCalidadDpi(dpi): { clase: 'baja'|'buena'|'excelente', texto: string }
}
```
