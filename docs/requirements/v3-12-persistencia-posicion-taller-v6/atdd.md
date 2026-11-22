# Especificación ATDD y Contratos de Prueba — [M12] Persistencia de Posición/Rotación (`V6`) + Taller

**Módulo:** `M12` (`v3-12-persistencia-posicion-taller-v6`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M12] Persistencia de geometría de estampa (V6) y exposición operativa en Taller (M07)
  Como Cliente y Operador de Taller de MZ Sublimaciones
  Quiero que la posición, rotación, medida en cm y DPI de cada estampa se guarden en MySQL y se muestren en taller
  Para producir exactamente la ubicación diseñada sin comprometer la seguridad financiera ni la retrocompatibilidad

  # ============================================================================
  # BLOQUE A: PERSISTENCIA Y VALIDACIÓN EN CHECKOUT
  # ============================================================================

  @happy-path @checkout @v6
  Escenario: El checkout online persiste geometría normalizada de cada archivo en detalle_pedido_archivos
    Dado un pedido web con un archivo FRENTE en posXPct=48.50, posYPct=32.75, anguloGrados=-15.00, anchoCm=21.00, altoCm=29.70 y dpiCalculado=310
    Cuando CheckoutProService inicia el checkout
    Entonces DetallePedidoArchivo almacena exactamente posXPct=48.50, posYPct=32.75, anguloGrados=-15.00, anchoCm=21.00, altoCm=29.70 y dpiCalculado=310

  @validacion @negativo
  Esquema del escenario: Coordenadas o dimensiones fuera de rango rechazan el checkout con 400 BAD_REQUEST
    Dado un CheckoutArchivoRequest con geometría inválida "<caso>"
    Cuando CheckoutProService valida el checkout
    Entonces lanza ResponseStatusException 400 con mensaje "<mensaje>"
    Y no persiste el pedido ni crea preferencia en Mercado Pago

    Ejemplos:
      | caso                | mensaje                                                                  |
      | posXPct negativo    | La posición horizontal de la estampa (posXPct) debe estar entre 0 y 100  |
      | posXPct > 100       | La posición horizontal de la estampa (posXPct) debe estar entre 0 y 100  |
      | posYPct negativo    | La posición vertical de la estampa (posYPct) debe estar entre 0 y 100    |
      | angulo < -180       | El ángulo de rotación de la estampa (anguloGrados) debe estar entre -180 y 180 |
      | anchoCm <= 0        | Las dimensiones físicas de la estampa (anchoCm / altoCm) deben ser mayores a cero |
      | dpiCalculado < 0    | El valor dpiCalculado no puede ser negativo                              |

  # ============================================================================
  # BLOQUE B: TALLER (M07), EXTRACCIÓN CARRITO Y PANEL ADMIN
  # ============================================================================

  @taller @rbac @rnf01
  Escenario: TallerPedidoService y TallerPedidoController exponen geometría al EMPLEADO ocultando costos
    Dado un DetallePedidoArchivo persistido con posXPct=50.00, posYPct=42.50, anguloGrados=90.00, anchoCm=10.00, altoCm=10.00 y dpiCalculado=280
    Cuando un operador EMPLEADO solicita el detalle GET "/api/pedidos/taller/600"
    Entonces el JSON expone los 6 campos de geometría dentro de items[].archivos[]
    Y NO expone costoTotal, gananciaEstimada ni costoUnitarioAplicado

  @frontend @checkout-payload @panel-taller
  Escenario: carrito-estado.js incluye geometría hacia checkout y pedidos.js la renderiza en /admin
    Dado unidades diseñadas con geometriaFrente y geometriaEspalda
    Cuando carrito-estado.js ejecuta extraerArchivosV3Item
    Entonces cada objeto archivo incluye posXPct, posYPct, anguloGrados, anchoCm, altoCm y dpiCalculado
    Y pedidos.js consulta "/api/pedidos/taller/" mostrando las especificaciones vía textContent
```

---

## 2. Matriz de Trazabilidad ATDD $\rightarrow$ TDD (AAA)

| Suite de Prueba | Escenario ATDD Cubierto | Nombre Semántico del Test (`should..._when...`) |
| :--- | :--- | :--- |
| **`EditorGeometriaTallerM12Test`** *(nuevo M12)* | Bloque A (`CA-01`, `CA-02`) | `shouldPersistNormalizedEditorGeometryOnArchivos_whenCheckoutWebIncludesPlacementData()` |
| **`EditorGeometriaTallerM12Test`** *(nuevo M12)* | Bloque A (`CA-02`) | `shouldRejectOutOfRangeEditorGeometryWithBadRequest_whenCheckoutIncludesInvalidCoordinates()` *(Parametrizado 9 casos)* |
| **`EditorGeometriaTallerM12Test`** *(nuevo M12)* | Bloque B (`CA-03`, `RNF01`) | `shouldExposePersistedEditorGeometryInTallerDetailWithoutExposingCosts_whenEmpleadoQueriesDetail()` |
| **`EditorGeometriaTallerM12Test`** *(nuevo M12)* | Bloque B (`CA-03`) | `shouldSerializeGeometryFieldsInTallerControllerJson_whenTallerDetailEndpointCalled()` |
| **`EditorGeometriaTallerM12Test`** *(nuevo M12)* | Bloque B (`CA-04`) | `shouldExtractEditorGeometryIntoCheckoutPayload_whenCarritoEstadoBuildsArchivos()` |
| **`EditorGeometriaTallerM12Test`** *(nuevo M12)* | Bloque A/B (`CA-01`, `CA-05`) | `shouldIncludeFlywayV6MigrationAndWorkshopGeometryRendering_whenInspectingMigrationAndPedidosJs()` |
| **`CheckoutProServiceTest`, `PedidoPresencialServiceTest`, `TallerPedidoServiceTest`, `TallerPedidoControllerTest`** | Retrocompatibilidad `M05`/`M06`/`M07` | Constructores sobrecargados compatibles al 100% |

---

## 3. Contratos SQL y DTO

### 3.1 Flyway `V6__m12_editor_geometria_estampa.sql`
```sql
ALTER TABLE detalle_pedido_archivos
    ADD COLUMN pos_x_pct DECIMAL(6,2) NULL,
    ADD COLUMN pos_y_pct DECIMAL(6,2) NULL,
    ADD COLUMN angulo_grados DECIMAL(6,2) NULL DEFAULT 0.00,
    ADD COLUMN ancho_cm DECIMAL(6,2) NULL,
    ADD COLUMN alto_cm DECIMAL(6,2) NULL,
    ADD COLUMN dpi_calculado INT NULL;
```

### 3.2 `CheckoutArchivoRequest` / `TallerArchivoDto`
- `CheckoutArchivoRequest`: `(cara, storageKey, nombreOriginal, contentType, tamanoBytes, posXPct, posYPct, anguloGrados, anchoCm, altoCm, dpiCalculado)` + constructor 5-arg.
- `TallerArchivoDto`: `(archivoId, cara, nombreOriginal, contentType, tamanoBytes, storageKey, descargaUrl, posXPct, posYPct, anguloGrados, anchoCm, altoCm, dpiCalculado)` + constructor 7-arg.
