# Especificación ATDD y Contratos de Prueba — [M03] Motor de Precios (`BigDecimal`), Carrito Dinámico & Personalización

**Módulo:** `M03` (`v3-03-motor-precios-carrito-personalizacion`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M03] Motor de Precios BigDecimal, Carrito Dinámico y Subida Privada de Diseños
  Como cliente y equipo operativo de MZ Sublimaciones
  Quiero cotizar carritos con acumulación exacta de tramos de Sublimación, precios fijos DTF/Tazas/Packs y subir diseños privados por cara
  Para garantizar precisión contable sin fuga de costos ni exposición de archivos confidenciales

  # ============================================================================
  # BLOQUE A: MOTOR DE PRECIOS BigDecimal (PricingEngineService)
  # ============================================================================

  @happy-path @param @precios @sublimacion
  Esquema del escenario: Cálculo exacto de las 5 tarifas oficiales de Sublimación (Matriz 3.4 A) en los límites de tramo
    Dado que existe un producto activo tipo FISICO_PERSONALIZADO categoría TEXTIL con técnica default SUBLIMACION
    Y existe la tarifa oficial SUBLIMACION "<estampa>" con costoInsumoTotal <costo> y tramos <p1>, <p2>, <p3>
    Cuando el motor cotiza <cantidad> unidades del producto con esa tarifa
    Entonces el precioUnitarioAplicado resulta <precio_esperado> en BigDecimal
    Y el subtotal de la línea resulta <subtotal_esperado>
    Y en la cotización interna el costoUnitarioAplicado resulta <costo> y la gananciaEstimada resulta <ganancia_esperada>
    Y el tramoSublimacionAplicado es "<tramo_esperado>" con faltanParaSiguienteTramo igual a <faltan>

    Ejemplos:
      | estampa           | cantidad | costo    | p1       | p2       | p3       | precio_esperado | subtotal_esperado | ganancia_esperada | tramo_esperado         | faltan |
      | Logo bolsillo     | 1        | 8542.00  | 11000.00 | 9500.00  | 9000.00  | 11000.00        | 11000.00          | 2458.00           | TRAMO_1_MINORISTA      | 4      |
      | Logo bolsillo     | 4        | 8542.00  | 11000.00 | 9500.00  | 9000.00  | 11000.00        | 44000.00          | 9832.00           | TRAMO_1_MINORISTA      | 1      |
      | Logo chico        | 5        | 8567.00  | 11000.00 | 9500.00  | 9000.00  | 9500.00         | 47500.00          | 4665.00           | TRAMO_2_SEMI_MAYORISTA | 5      |
      | Media hoja        | 9        | 8710.00  | 11200.00 | 9700.00  | 9200.00  | 9700.00         | 87300.00          | 8910.00           | TRAMO_2_SEMI_MAYORISTA | 1      |
      | Hoja A4 completa  | 10       | 8920.00  | 11500.00 | 10000.00 | 9500.00  | 9500.00         | 95000.00          | 5800.00           | TRAMO_3_MAYORISTA      | 0      |
      | Frente + espalda  | 15       | 11840.00 | 15000.00 | 13500.00 | 12800.00 | 12800.00        | 192000.00         | 14400.00          | TRAMO_3_MAYORISTA      | 0      |

  @happy-path @precios @sublimacion @mixto
  Escenario: Acumulación de Q_sub sumando prendas de Sublimación de distintos talles, colores y estampas
    Dado que el cliente arma un carrito con:
      | producto           | estampa          | talle | color  | cantidad |
      | Remera Spun Blanca | Logo bolsillo    | M     | Blanco | 2        |
      | Remera Spun Gris   | Frente + espalda | XL    | Gris   | 3        |
    Cuando el motor ejecuta la cotización del carrito
    Entonces cantidadSublimacionTotal (Q_sub) resulta 5
    Y tramoSublimacionAplicado es "TRAMO_2_SEMI_MAYORISTA" con faltanParaSiguienteTramo igual a 5
    Y la línea 1 aplica precioUnitario 9500.00 (ahorro 3000.00, requiereDosCaras falso)
    Y la línea 2 aplica precioUnitario 13500.00 (ahorro 4500.00, requiereDosCaras verdadero)
    Y el total del carrito es 59500.00 y el ahorroTotalSublimacion es 7500.00
    Y el montoSena50 es 29750.00 y saldoRestanteConSena50 es 29750.00

  @happy-path @precios @exclusion
  Escenario: DTF, Taza y Digital Pack NO acumulan para el tramo Q_sub de Sublimación
    Dado que el cliente tiene en el carrito:
      | tipo                | categoria | tecnica     | estampa          | cantidad |
      | FISICO_PERSONALIZADO| TEXTIL    | SUBLIMACION | Hoja A4 completa | 4        |
      | FISICO_PERSONALIZADO| TEXTIL    | DTF         | Logo chico       | 3        |
      | FISICO_LISO         | TAZA      | NONE        |                  | 5        |
      | DIGITAL_PACK        | DIGITAL   | NONE        |                  | 2        |
    Cuando el motor ejecuta la cotización del carrito
    Entonces cantidadSublimacionTotal (Q_sub) se mantiene en 4 (no 14 ni 7)
    Y tramoSublimacionAplicado es "TRAMO_1_MINORISTA" aplicando 11500.00 a la línea de Sublimación
    Y acumulaSublimacion es verdadero solo en la línea SUBLIMACION y falso en DTF, TAZA y DIGITAL_PACK

  @happy-path @param @precios @dtf
  Esquema del escenario: Precios fijos DTF oficiales (Matriz 3.4 B) sin descuento por volumen
    Dado que existe un producto activo tipo FISICO_PERSONALIZADO categoría TEXTIL con técnica default DTF
    Y existe la tarifa oficial DTF "<estampa>" con costoInsumoTotal <costo> y precioTramo1 <precio_fijo>
    Cuando el motor cotiza <cantidad> unidades con esa tarifa DTF
    Entonces el precioUnitarioAplicado resulta <precio_fijo> sin importar la cantidad
    Y acumulaSublimacion es falso
    Y en la cotización interna costoUnitarioAplicado es <costo>

    Ejemplos:
      | estampa                       | cantidad | costo    | precio_fijo |
      | Logo chico                    | 1        | 13917.00 | 17375.00    |
      | Logo chico                    | 12       | 13917.00 | 17375.00    |
      | Pecho / A4                    | 6        | 15833.00 | 20250.00    |
      | Grande                        | 4        | 17750.00 | 23125.00    |
      | Espalda                       | 2        | 23500.00 | 31750.00    |
      | Pedido mínimo (1 remera = 1m) | 1        | 35000.00 | 49000.00    |

  @happy-path @precios @taza @digital
  Escenario: Cotización de Taza bajo producción (stock insuficiente) y Digital Pack con Seña 50% universal
    Dado un producto "Taza Cerámica Blanca" FISICO_LISO categoría TAZA con precioFijo 6500.00, costoFijo 2900.00 y stockActual 1
    Y un producto "Pack Cumpleaños Infantil" DIGITAL_PACK categoría DIGITAL con precioFijo 4500.00 y costoFijo 0.00
    Cuando se cotizan 3 unidades de "Taza Cerámica Blanca" y 1 unidad de "Pack Cumpleaños Infantil"
    Entonces el total es 24000.00, montoSena50 es 12000.00 y saldoRestanteConSena50 es 12000.00
    Y la línea "Taza Cerámica Blanca" indica disponibleBajoProduccion verdadero
    Y la línea "Pack Cumpleaños Infantil" indica disponibleBajoProduccion falso y costoUnitarioAplicado 0.00 en cotización interna

  @happy-path @precios @redondeo
  Escenario: Redondeo HALF_UP exacto para seña del 50% en totales con importe impar
    Dado un carrito cuyo total en BigDecimal es 17375.00
    Cuando se calcula el desglose de seña 50%
    Entonces montoSena50 resulta 8687.50 y saldoRestanteConSena50 resulta 8687.50
    Y montoSena50 + saldoRestanteConSena50 es exactamente igual a 17375.00

  @edge-case @param @validacion
  Esquema del escenario: Rechazo de solicitudes inválidas o inconsistentes en PricingEngineService
    Cuando se envía una cotización con condición inválida "<caso>"
    Entonces el servicio lanza ResponseStatusException con código <http_status> y mensaje "<mensaje>"

    Ejemplos:
      | caso                                | http_status | mensaje                                                                        |
      | carrito vacío o nulo                | 400         | El carrito debe contener al menos un ítem para cotizar                         |
      | cantidad cero o negativa            | 400         | La cantidad de cada ítem debe ser mayor o igual a 1                            |
      | textil personalizado sin tarifa     | 400         | Los productos textiles personalizados requieren seleccionar una tarifa válida  |
      | técnica no coincide con la tarifa   | 400         | La técnica seleccionada no coincide con la tarifa de estampado elegida         |
      | tarifa enviada en pack digital      | 400         | Este tipo de producto no admite tarifas de estampado                           |
      | producto inexistente                | 404         | Producto no encontrado                                                         |
      | tarifa inexistente                  | 404         | Tarifa de estampado no encontrada                                              |
      | insumo base inexistente             | 404         | Insumo base seleccionado no encontrado                                         |
      | producto inactivo                   | 409         | El producto seleccionado no se encuentra disponible                            |
      | tarifa inactiva                     | 409         | La tarifa de estampado seleccionada no está activa                             |
      | insumo consumible o inactivo        | 409         | El insumo base seleccionado no es una variante válida para venta               |
      | producto fijo sin precio positivo   | 409         | El producto no tiene un precio válido configurado                              |

  # ============================================================================
  # BLOQUE B: SUBIDA PRIVADA DE DISEÑOS Y SEGURIDAD ANTI-EXPOSICIÓN
  # ============================================================================

  @happy-path @param @disenos @storage
  Esquema del escenario: Subida pública de diseño JPG, PNG o PDF persiste en ObjectStorageService bajo prefijo privado
    Dado un archivo válido "<nombre_archivo>" con tipo "<mime>" y firma binaria auténtica
    Cuando el cliente lo sube a POST "/api/publico/disenos/upload?cara=<cara>"
    Entonces ObjectStorageService.upload es invocado con StorageVisibility.PRIVATE y carpeta "disenos-clientes"
    Y la respuesta retorna HTTP 200 OK con storageKey con prefijo "private/disenos-clientes/", cara "<cara_esperada>" y nombre sanitizado

    Ejemplos:
      | nombre_archivo   | mime            | cara    | cara_esperada |
      | frente logo.png  | image/png       | FRENTE  | FRENTE        |
      | dorso final.jpg  | image/jpeg      | espalda | ESPALDA       |
      | vector arte.pdf  | application/pdf |         | UNICA         |

  @happy-path @edge-case @disenos @doble-cara
  Escenario: Subida doble cara Frente + Espalda y limpieza automática si falla el segundo archivo
    Dado que el archivo "frente" es un PNG válido y el archivo "espalda" posee bytes falsos de PDF
    Cuando el cliente invoca POST "/api/publico/disenos/upload-doble-cara"
    Entonces el sistema responde HTTP 400 BAD_REQUEST por el archivo de espalda inválido
    Y ejecuta ObjectStorageService.deleteIfExists sobre la clave ya subida del archivo frente para no dejar huérfanos

  @edge-case @param @disenos @validacion
  Esquema del escenario: Rechazo de diseños vacíos, mayores a 10 MB, corruptos o con cara inválida
    Cuando se intenta subir un diseño con defecto "<defecto>" y cara "<cara>"
    Entonces el sistema responde HTTP 400 BAD_REQUEST y no invoca ObjectStorageService.upload

    Ejemplos:
      | defecto          | cara     |
      | archivo vacío    | UNICA    |
      | mayor a 10 MB    | UNICA    |
      | firma PNG falsa  | UNICA    |
      | firma PDF falsa  | FRENTE   |
      | cara inexistente | LATERAL  |

  @seguridad @disenos @rbac
  Escenario: Aislamiento de diseños privados frente a acceso público y autorización estricta en taller
    Dado que existe un diseño almacenado con clave "private/disenos-clientes/abc-123.png"
    Cuando un visitante anónimo intenta acceder vía GET "/api/publico/disenos/private%2Fdisenos-clientes%2Fabc-123.png" o "/storage/public/..."
    Entonces el acceso es rechazado con HTTP 403 FORBIDDEN o HTTP 400 BAD_REQUEST
    Y cuando se consulta GET "/api/pedidos/disenos/privado?storageKey=private/disenos-clientes/abc-123.png":
      | Rol / Sesión | Código HTTP Esperado | Comportamiento                                              |
      | Anónimo      | 401 UNAUTHORIZED     | Bloqueado sin sesión                                        |
      | CLIENTE      | 403 FORBIDDEN        | Bloqueado para clientes                                     |
      | EMPLEADO     | 200 OK               | Transfiere bytes vía StreamingResponseBody                  |
      | ADMIN        | 200 OK               | Transfiere bytes vía StreamingResponseBody                  |
    Y si EMPLEADO o ADMIN solicita "storageKey=private/packs-digitales/pack.rar" en ese endpoint responde HTTP 400 BAD_REQUEST

  # ============================================================================
  # BLOQUE C: ENDPOINTS PÚBLICOS SIN COSTOS & NO-REGRESIÓN JS/UI
  # ============================================================================

  @seguridad @carrito @publico
  Escenario: POST /api/publico/carrito/cotizar devuelve cotización completa sin filtrar costos ni ganancias
    Dado un carrito válido enviado por un usuario anónimo a POST "/api/publico/carrito/cotizar"
    Cuando el controlador responde HTTP 200 OK
    Entonces el cuerpo JSON contiene "total", "montoSena50", "cantidadSublimacionTotal" y "tramoSublimacionAplicado"
    Y el JSON NO contiene los atributos "costoUnitarioAplicado", "costoSubtotal", "costoTotal" ni "gananciaEstimada"

  @seguridad @insumos @publico
  Escenario: GET /api/publico/insumos-disponibles filtra activos no consumibles sin costos ni stock numérico
    Dado que existen insumos activos físicos (con stock 0 y stock 10) e insumos consumibles activos
    Cuando un usuario anónimo consulta GET "/api/publico/insumos-disponibles?categoria=TEXTIL_SUBLIMACION"
    Entonces el sistema responde HTTP 200 OK excluyendo consumibles
    Y cada DTO incluye "id", "nombre", "categoria", "talle", "color", "disponibleBajoProduccion"
    Y el JSON NO contiene "costoUnitario", "stockActual" ni "stockMinimo"

  @ui @regresion @js
  Escenario: Scripts actualizados del configurador y carrito conservan sintaxis válida y protección de cuota localStorage
    Cuando se ejecutan ViewRenderingTest y CartStorageQuotaTest
    Entonces todos los módulos JS superan "node --check" sin errores
    Y carrito-estado.js funciona tanto con fetch activo en navegador como en el harness Node VM sin Base64 en localStorage
```

---

## 2. Contratos de Interfaz Java y Excepciones

### 2.1. Nuevos Enums (`com.analista.mzsublimaciones.Model`)
```java
public enum TramoSublimacion {
    NINGUNO,
    TRAMO_1_MINORISTA,
    TRAMO_2_SEMI_MAYORISTA,
    TRAMO_3_MAYORISTA
}

public enum CaraDiseno {
    UNICA,
    FRENTE,
    ESPALDA
}
```

### 2.2. DTOs (`com.analista.mzsublimaciones.Dto`)
```java
public record CotizacionItemRequest(
        Integer productoId,
        Long tarifaEstampadoId,
        Long insumoBaseId,
        TecnicaEstampado tecnica,
        Integer cantidad,
        String talle,
        String color
) {}

public record CotizacionCarritoRequest(
        List<CotizacionItemRequest> items
) {}

public record CotizacionItemPublicoDto(
        Integer productoId,
        String nombreProducto,
        TipoProducto tipoProducto,
        CategoriaProducto categoriaComercial,
        TecnicaEstampado tecnicaAplicada,
        Long tarifaEstampadoId,
        String nombreEstampa,
        String medidaCm,
        Long insumoBaseId,
        String talle,
        String color,
        int cantidad,
        boolean acumulaSublimacion,
        boolean requiereDosCaras,
        BigDecimal precioListaUnitario,
        BigDecimal precioUnitarioAplicado,
        BigDecimal ahorroLinea,
        BigDecimal subtotal,
        boolean disponibleBajoProduccion
) {}

public record CotizacionCarritoPublicaResponse(
        List<CotizacionItemPublicoDto> items,
        int cantidadTotalUnidades,
        int cantidadSublimacionTotal,
        TramoSublimacion tramoSublimacionAplicado,
        int faltanParaSiguienteTramo,
        TramoSublimacion siguienteTramoSublimacion,
        String mensajeProgresoSublimacion,
        BigDecimal ahorroTotalSublimacion,
        BigDecimal total,
        BigDecimal montoSena50,
        BigDecimal saldoRestanteConSena50
) {}

public record CotizacionItemInterno(
        CotizacionItemPublicoDto publico,
        BigDecimal costoUnitarioAplicado,
        BigDecimal costoSubtotal
) {}

public record CotizacionCarritoInterna(
        List<CotizacionItemInterno> items,
        CotizacionCarritoPublicaResponse resumenPublico,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaEstimada,
        BigDecimal montoSena50,
        BigDecimal saldoRestanteConSena50
) {}

public record DisenoClienteUploadResponse(
        String storageKey,
        String clave,
        CaraDiseno cara,
        String nombreOriginal,
        String nombre,
        String contentType,
        long tamanoBytes
) {}

public record DisenoDobleCaraResponse(
        DisenoClienteUploadResponse frente,
        DisenoClienteUploadResponse espalda
) {}

public record InsumoVariantePublicaDto(
        Long id,
        String nombre,
        CategoriaInsumo categoria,
        String talle,
        String color,
        boolean disponibleBajoProduccion
) {}
```

### 2.3. Servicios y Controladores
```java
// Service: PricingEngineService
public CotizacionCarritoInterna cotizarInterno(CotizacionCarritoRequest request);
public CotizacionCarritoPublicaResponse cotizarPublico(CotizacionCarritoRequest request);

// Service: DisenoClienteService
public DisenoClienteUploadResponse subirDiseno(MultipartFile file, CaraDiseno cara);
public DisenoDobleCaraResponse subirDisenoDobleCara(MultipartFile frente, MultipartFile espalda);
public StoredObject abrirStreamPrivado(String storageKey);

// Controller: PublicCarritoController (@RequestMapping("/api/publico"))
@PostMapping("/carrito/cotizar")
public CotizacionCarritoPublicaResponse cotizar(@RequestBody CotizacionCarritoRequest request);

@GetMapping("/insumos-disponibles")
public List<InsumoVariantePublicaDto> listarInsumosDisponibles(
        @RequestParam(name = "categoria", required = false) CategoriaInsumo categoria);

// Controller: DisenoUploadController (@RequestMapping("/api/publico/disenos"))
@PostMapping("/upload")
public ResponseEntity<DisenoClienteUploadResponse> uploadDiseno(
        @RequestPart("file") MultipartFile file,
        @RequestParam(name = "cara", required = false, defaultValue = "UNICA") String cara);

@PostMapping("/upload-doble-cara")
public ResponseEntity<DisenoDobleCaraResponse> uploadDobleCara(
        @RequestPart("frente") MultipartFile frente,
        @RequestPart("espalda") MultipartFile espalda);

// Controller: PedidoController o TallerDisenoController (protegido bajo /api/pedidos/** -> ADMIN | EMPLEADO)
@GetMapping("/api/pedidos/disenos/privado")
public ResponseEntity<StreamingResponseBody> descargarDisenoPrivado(@RequestParam("storageKey") String storageKey);
```

### 2.4. Tabla de Excepciones Tipadas (`ResponseStatusException`)
| Condición | HttpStatus | Mensaje exacto esperado |
| :--- | :---: | :--- |
| Carrito nulo o vacío | `400 BAD_REQUEST` | `El carrito debe contener al menos un ítem para cotizar` |
| Cantidad `< 1` o `productoId == null` | `400 BAD_REQUEST` | `La cantidad de cada ítem debe ser mayor o igual a 1` / `El identificador de producto es obligatorio` |
| Textil personalizado sin tarifa | `400 BAD_REQUEST` | `Los productos textiles personalizados requieren seleccionar una tarifa válida` |
| Técnica incompatible con tarifa | `400 BAD_REQUEST` | `La técnica seleccionada no coincide con la tarifa de estampado elegida` |
| Tarifa enviada en Liso/Taza/Pack Digital | `400 BAD_REQUEST` | `Este tipo de producto no admite tarifas de estampado` |
| Producto / Tarifa / Insumo no encontrado | `404 NOT_FOUND` | `Producto no encontrado` / `Tarifa de estampado no encontrada` / `Insumo base seleccionado no encontrado` |
| Producto, Tarifa o Insumo inactivo/consumible | `409 CONFLICT` | Según entidad inactiva o consumible |
| Precio fijo faltante o `<= 0` | `409 CONFLICT` | `El producto no tiene un precio válido configurado` |
| Archivo vacío, `> 10MB`, firma falsa o `cara` inválida | `400 BAD_REQUEST` | Mensajes descriptivos explícitos |
| `storageKey` ajena a `private/disenos-clientes/` | `400 BAD_REQUEST` | `Clave de diseño privado inválida` |
| Intento público de leer clave `private/` | `403 FORBIDDEN` | Acceso denegado |

---

## 3. Matriz de Trazabilidad ATDD $\rightarrow$ Tests AAA (JUnit 5)

| Criterio / Bloque | Escenario Gherkin | Clase de Test AAA | Métodos `should[Behavior]_[WhenCondition]()` |
| :--- | :--- | :--- | :--- |
| `CA-01`, `RN-01` | Matriz 3.4 A tramos `1,4,5,9,10,15` | `PricingEngineServiceTest` | `shouldApplyExactSublimacionTierPricesAndCosts_whenOfficialMatrixThresholdsAreEvaluated()` (`@ParameterizedTest`) |
| `CA-01`, `RN-02` | Acumulación mixta de prendas Sublimación | `PricingEngineServiceTest` | `shouldAccumulateQSubAcrossMixedStampsColorsAndSizes_whenMultipleSublimacionItemsExist()` |
| `CA-01`, `RN-02` | Exclusión DTF, Taza y Pack de $Q_{\text{sub}}$ | `PricingEngineServiceTest` | `shouldExcludeDtfTazaAndDigitalPackFromQSub_whenCartContainsMixedProductTypes()` |
| `CA-02` | Matriz 3.4 B DTF precio fijo | `PricingEngineServiceTest` | `shouldApplyFixedDtfPricesWithoutVolumeDiscount_whenOfficialDtfRatesAreUsed()` (`@ParameterizedTest`) |
| `CA-02`, `RN-03` | Taza "A Producir" y Digital Pack | `PricingEngineServiceTest` | `shouldQuoteTazaAsAvailableUnderProductionAndDigitalPackWithZeroCost_whenStockIsInsufficient()` |
| `CA-03` | Redondeo `HALF_UP` seña 50% impar | `PricingEngineServiceTest` | `shouldCalculateHalfUpFiftyPercentDepositWithExactSum_whenTotalIsOddAmount()` |
| `CA-04` | Validaciones `400`/`404`/`409` en motor | `PricingEngineServiceTest` | `shouldRejectInvalidOrInconsistentCartQuote_whenValidationFails()` (`@ParameterizedTest` + `assertThrows`) |
| `CA-05`, `RN-05` | Subida `PNG`/`JPG`/`PDF` a `PRIVATE` | `DisenoClienteServiceTest` | `shouldUploadDesignToPrivateDisenosClientesFolder_whenFormatAndCaraAreValid()` (`@ParameterizedTest`) |
| `CA-05`, `RN-04` | Doble cara y rollback sin huérfanos | `DisenoClienteServiceTest` | `shouldDeleteFrontFileFromStorage_whenBackFileUploadFailsInDoubleFace()` |
| `CA-05` | Rechazo vacío, `>10MB`, falsos y `cara` | `DisenoClienteServiceTest` | `shouldRejectInvalidFileOrCaraAndNeverCallStorage_whenInputIsInvalid()` (`@ParameterizedTest` + `assertThrows`) |
| `CA-06`, `RN-06` | `POST /api/publico/carrito/cotizar` sin costos | `PublicCarritoControllerTest` | `shouldReturnPublicQuoteWithoutInternalCosts_whenCartIsQuotedAnonymously()` |
| `CA-07`, `RN-06` | `GET /api/publico/insumos-disponibles` | `PublicCarritoControllerTest` | `shouldListActiveNonConsumableVariantsWithoutCostOrNumericStock_whenPublicRequested()` |
| `CA-06`, `RNF01` | Bloqueo `private/` público y RBAC taller | `PublicCarritoControllerTest` / `DisenoUploadControllerTest` / `SecurityAccessTest` | `shouldBlockPrivateDesignOnPublicEndpointsAndAllowWorkshopStreamingOnlyForAdminAndEmpleado()` |
| `CA-07`, `RN-07` | No-regresión cuota `localStorage` y sintaxis JS | `CartStorageQuotaTest` & `ViewRenderingTest` | Suites existentes actualizadas/verificadas al 100% |
