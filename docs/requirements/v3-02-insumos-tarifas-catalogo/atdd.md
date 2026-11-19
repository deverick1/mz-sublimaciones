# Especificación ATDD y Contratos de Prueba — [M02] Insumos Base, Tarifas Oficiales, Catálogo & Consumibles

**Módulo:** `M02` (`v3-02-insumos-tarifas-catalogo`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M02] Insumos Base, Tarifas Oficiales de Estampado, Consumibles y Catálogo v3.1
  Como equipo de MZ Sublimaciones
  Quiero administrar insumos reales por talle/color, consumibles, tarifas oficiales de Sublimación/DTF y catálogo filtrable con portadas en Object Storage
  Para operar con costos reales en BigDecimal, trazabilidad de movimientos y cero fuga de márgenes internos

  # ============================================================================
  # BLOQUE A: INSUMOS BASE, CONSUMIBLES, MOVIMIENTO DE STOCK Y ALERTAS
  # ============================================================================

  @happy-path @insumos @reposicion
  Escenario: Alta y reposición de InsumoBase con BigDecimal registra MovimientoStock REPOSICION
    Dado que el ADMIN crea un InsumoBase "Remera Spun Blanca" categoría TEXTIL_SUBLIMACION talle "M" color "Blanco" stockActual 10 stockMinimo 5 costoUnitario 4500.00
    Cuando el ADMIN registra una reposición de 15 unidades con motivo "Compra mayorista proveedor"
    Entonces el stockActual del insumo se actualiza a 25
    Y se persiste un MovimientoStock con tipo REPOSICION, cantidadDelta +15, stockResultante 25 y usuario ADMIN responsable

  @happy-path @consumibles @empleado
  Escenario: Baja manual de consumible por EMPLEADO descuenta stock y audita MovimientoStock
    Dado que existe un InsumoBase activo "Rollo DTF 60cm" con categoria CONSUMIBLE, esConsumible verdadero, stockActual 3 y stockMinimo 2
    Cuando un usuario con rol "EMPLEADO" registra una baja de consumo de 1 unidad con motivo "Inicio rollo nuevo en impresora"
    Entonces el stockActual del consumible se actualiza a 2
    Y se persiste un MovimientoStock con tipo BAJA_CONSUMIBLE, cantidadDelta -1, stockResultante 2 y usuario EMPLEADO responsable

  @edge-case @consumibles @regla-negocio
  Escenario: Rechazo con 409 Conflict al intentar dar de baja como consumible un insumo físico no consumible
    Dado que existe un InsumoBase "Remera Algodón Negra" con esConsumible falso y activo verdadero
    Cuando se solicita una baja de consumo de 1 unidad sobre ese insumo
    Entonces el sistema responde HTTP 409 CONFLICT indicando que el insumo no es un consumible habilitado para baja manual
    Y no modifica el stockActual ni registra MovimientoStock

  @edge-case @consumibles @validacion
  Esquema del escenario: Validación de cantidad y motivo al registrar baja manual de consumible
    Dado que existe un consumible activo con id 10
    Cuando se envía una baja de consumo con cantidad <cantidad> y motivo "<motivo>"
    Entonces el sistema responde HTTP 400 BAD_REQUEST con mensaje "<mensaje_error>"

    Ejemplos:
      | cantidad | motivo         | mensaje_error                                    |
      | 0        | Resma abierta  | La cantidad a descontar debe ser mayor a cero    |
      | -2       | Resma abierta  | La cantidad a descontar debe ser mayor a cero    |
      | 1        |                | El motivo del consumo es obligatorio             |

  @happy-path @alertas
  Escenario: Clasificación de alertas separa stock negativo (A Producir) y bajo mínimo inclusivo (<=)
    Dado que existen los siguientes insumos en inventario:
      | nombre                  | stockActual | stockMinimo | activo |
      | Remera Sublimada L      | -3          | 5           | true   |
      | Taza Sublimable Blanca  | 5           | 5           | true   |
      | Papel Sublimación A4    | 0           | 2           | true   |
      | Remera DTF M            | 6           | 5           | true   |
      | Insumo Descontinuado    | -1          | 10          | false  |
    Cuando el ADMIN consulta las alertas de stock en GET "/api/insumos-base/alertas"
    Entonces "requierenReposicion" contiene únicamente a "Remera Sublimada L"
    Y "bajoMinimo" contiene exactamente a "Taza Sublimable Blanca" y "Papel Sublimación A4"
    Y "Remera DTF M" e "Insumo Descontinuado" no aparecen en ninguna lista de alerta

  # ============================================================================
  # BLOQUE B: TARIFAS DE ESTAMPADO Y SEED OFICIAL 3.4 A / 3.4 B
  # ============================================================================

  @happy-path @tarifas @seed
  Escenario: Catálogo oficial de tarifas contiene las 10 tarifas exactas (5 Sublimación y 5 DTF) en BigDecimal
    Dado que Flyway ejecutó la migración V2 con el seed oficial de tarifas
    Cuando se consultan las tarifas activas por técnica
    Entonces existen 5 tarifas SUBLIMACION con sus 3 tramos exactos ("Logo bolsillo", "Logo chico", "Media hoja", "Hoja A4 completa", "Frente + espalda")
    Y existen 5 tarifas DTF con sus valores y entranPorMetro exactos ("Logo chico", "Pecho / A4", "Grande", "Espalda", "Pedido mínimo (1 remera = 1m)")

  @happy-path @tarifas @admin
  Escenario: Alta de nueva tarifa SUBLIMACION válida por ADMIN
    Cuando el ADMIN crea una tarifa técnica SUBLIMACION "Manga" medida "12 x 12" costo 8800.00 tramos 11800.00, 10200.00, 9600.00
    Entonces la tarifa se persiste activa con precios exactos en BigDecimal

  @edge-case @tarifas @validacion
  Esquema del escenario: Validación de técnica, costos y orden decreciente de tramos en tarifas
    Cuando el ADMIN intenta guardar una tarifa con tecnica "<tecnica>", costo <costo>, tramo1 <t1>, tramo2 <t2>, tramo3 <t3> y entranPorMetro <epm>
    Entonces el sistema responde HTTP 400 BAD_REQUEST con mensaje "<mensaje_error>"

    Ejemplos:
      | tecnica     | costo    | t1       | t2       | t3       | epm | mensaje_error                                                      |
      | NONE        | 5000.00  | 9000.00  |          |          |     | La técnica de estampado debe ser SUBLIMACION o DTF                 |
      | SUBLIMACION | 0.00     | 11000.00 | 9500.00  | 9000.00  |     | El costo del insumo debe ser mayor a cero                          |
      | SUBLIMACION | 8500.00  | 10000.00 | 11000.00 | 9000.00  |     | En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3 |
      | SUBLIMACION | 8500.00  | 11000.00 | 9500.00  | 9800.00  |     | En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3 |
      | DTF         | 15000.00 | 20000.00 |          |          | 0   | En DTF la cantidad por metro debe ser mayor o igual a 1            |

  @edge-case @tarifas @duplicado
  Escenario: Rechazo con 409 Conflict al crear tarifa duplicada para la misma técnica y nombre
    Dado que ya existe una tarifa SUBLIMACION con nombre "Logo chico"
    Cuando el ADMIN intenta crear otra tarifa SUBLIMACION con nombre "logo chico"
    Entonces el sistema responde HTTP 409 CONFLICT indicando que ya existe una tarifa con ese nombre para la técnica

  @happy-path @tarifas @publico
  Escenario: Consulta pública de tarifas filtra por técnica y omite costos internos
    Dado que existen tarifas activas e inactivas en SUBLIMACION y DTF
    Cuando un visitante consulta GET "/api/publico/tarifas?tecnica=SUBLIMACION"
    Entonces responde HTTP 200 con las tarifas activas de SUBLIMACION
    Y el JSON retornado NO contiene el campo "costoInsumoTotal"

  # ============================================================================
  # BLOQUE C: PRODUCTOS V3.1, PORTADAS EN OBJECT STORAGE Y CATÁLOGO FILTRABLE
  # ============================================================================

  @happy-path @productos @storage
  Escenario: Subida de portada PNG válida guarda en ObjectStorageService público y actualiza imagenPortadaUrl
    Dado que existe un Producto activo con id 15
    Cuando el ADMIN sube una imagen PNG válida de 1 KB en POST "/api/admin/productos/15/portada"
    Entonces se invoca ObjectStorageService.upload con visibilidad PUBLIC y carpeta "portadas"
    Y el producto queda con imagenPortadaUrl igual a la URL pública generada

  @edge-case @productos @storage @validacion
  Esquema del escenario: Rechazo de archivo de portada inválido o fuera de límite
    Dado que existe un Producto activo con id 15
    Cuando el ADMIN sube un archivo con contenido "<tipo_contenido>" y tamaño <tamano>
    Entonces el sistema responde HTTP 400 BAD_REQUEST con mensaje "<mensaje_error>"
    Y no invoca ObjectStorageService.upload

    Ejemplos:
      | tipo_contenido | tamano  | mensaje_error                                           |
      | vacio          | 0       | El archivo de portada es obligatorio                    |
      | texto-plano    | 128     | La portada debe ser una imagen PNG o JPEG válida        |
      | png-excedido   | 5242881 | La portada no puede superar los 5 MB                    |

  @happy-path @catalogo @publico
  Escenario: Catálogo público filtra por categoría y tipo, marca disponibleBajoProduccion y oculta costoFijo
    Dado que existen productos publicados:
      | nombre             | categoriaComercial | tipo                | stockInsumoBase | costoFijo |
      | Remera Personaliz. | TEXTIL             | FISICO_PERSONALIZADO| 0               | 6000.00   |
      | Taza Mágica        | TAZA               | FISICO_LISO         | 10              | 2500.00   |
      | Pack Día del Padre | DIGITAL            | DIGITAL_PACK        | null            | 0.00      |
    Cuando el cliente consulta GET "/api/publico/productos?categoria=TEXTIL&tipo=FISICO_PERSONALIZADO"
    Entonces responde HTTP 200 conteniendo únicamente "Remera Personaliz."
    Y "disponibleBajoProduccion" es verdadero
    Y el JSON retornado NO expone el campo "costoFijo" ni "archivoDigitalKey"

  # ============================================================================
  # BLOQUE D: SEGURIDAD RBAC M02 Y NO EXPOSICIÓN DE COSTOS A EMPLEADO
  # ============================================================================

  @seguridad @rbac @m02
  Esquema del escenario: Control de acceso por rol sobre endpoints de insumos-base, tarifas y productos
    Dado un usuario autenticado con rol "<rol>"
    Cuando solicita GET "<endpoint>"
    Entonces el sistema responde HTTP <codigo_esperado>

    Ejemplos:
      | rol      | endpoint                       | codigo_esperado |
      | EMPLEADO | /api/insumos-base/consumibles  | 200             |
      | EMPLEADO | /api/insumos-base              | 403             |
      | EMPLEADO | /api/insumos-base/alertas      | 403             |
      | EMPLEADO | /api/admin/tarifas             | 403             |
      | EMPLEADO | /api/admin/productos           | 403             |
      | CLIENTE  | /api/insumos-base/consumibles  | 403             |
      | CLIENTE  | /api/admin/tarifas             | 403             |
      | ADMIN    | /api/insumos-base              | 200             |
      | ADMIN    | /api/insumos-base/alertas      | 200             |
      | ADMIN    | /api/admin/tarifas             | 200             |
      | ADMIN    | /api/admin/productos           | 200             |

  @seguridad @costos @empleado
  Escenario: Listado de consumibles para EMPLEADO nunca expone costoUnitario en JSON
    Dado un usuario autenticado con rol "EMPLEADO"
    Cuando solicita GET "/api/insumos-base/consumibles"
    Entonces responde HTTP 200
    Y ningún objeto del JSON contiene la propiedad "costoUnitario"
```

---

## 2. Contratos de Interfaz Exactos (Java)

### 2.1. Enums y Entidades (`com.analista.mzsublimaciones.Model`)

* **Enums:**
  * `CategoriaInsumo`: `TEXTIL_SUBLIMACION`, `TEXTIL_DTF`, `TAZA`, `CONSUMIBLE`
  * `TipoMovimientoStock`: `VENTA`, `CANCELACION`, `REPOSICION`, `BAJA_CONSUMIBLE`, `AJUSTE`
  * `TecnicaEstampado`: `SUBLIMACION`, `DTF`, `NONE`
  * `TipoProducto`: `FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK`
  * `CategoriaProducto`: `TEXTIL`, `TAZA`, `DIGITAL`
* **Entidad `InsumoBase` (tabla `insumos_base`):**
  * `id (Long)`, `nombre (String)`, `categoria (CategoriaInsumo)`, `talle (String nullable)`, `color (String nullable)`, `stockActual (int)`, `stockMinimo (int)`, `costoUnitario (BigDecimal, DECIMAL(12,2))`, `esConsumible (boolean)`, `activo (boolean = true)`.
* **Entidad `MovimientoStock` (tabla `movimientos_stock`):**
  * `id (Long)`, `insumoBase (InsumoBase FK not null)`, `tipo (TipoMovimientoStock)`, `cantidadDelta (int)`, `stockResultante (int)`, `pedidoId (Integer nullable — se vinculará FK formal en M05)`, `motivo (String length 500)`, `usuario (Usuario FK nullable)`, `fecha (LocalDateTime)`.
* **Entidad `TarifaEstampado` (tabla `tarifas_estampado`, UK `(tecnica, nombre_estampa)`):**
  * `id (Long)`, `tecnica (TecnicaEstampado)`, `nombreEstampa (String)`, `medidaCm (String)`, `entranPorMetro (Integer nullable)`, `costoInsumoTotal (BigDecimal, DECIMAL(12,2))`, `precioTramo1 (BigDecimal, DECIMAL(12,2))`, `precioTramo2 (BigDecimal nullable, DECIMAL(12,2))`, `precioTramo3 (BigDecimal nullable, DECIMAL(12,2))`, `activo (boolean = true)`.
* **Evolución en `Producto` (tabla `productos`):**
  * Campos añadidos conservando todos los campos previos para retrocompatibilidad:
    * `@Enumerated(EnumType.STRING) private TipoProducto tipo = TipoProducto.FISICO_PERSONALIZADO;`
    * `@Enumerated(EnumType.STRING) private CategoriaProducto categoriaComercial = CategoriaProducto.TEXTIL;`
    * `@Enumerated(EnumType.STRING) private TecnicaEstampado tecnicaDefault = TecnicaEstampado.SUBLIMACION;`
    * `@Column(name = "precio_fijo", precision = 12, scale = 2) private BigDecimal precioFijo;`
    * `@Column(name = "costo_fijo", precision = 12, scale = 2) private BigDecimal costoFijo;`
    * `@Column(name = "archivo_digital_key", length = 500) private String archivoDigitalKey;`
    * `@Column(name = "imagen_portada_url", length = 500) private String imagenPortadaUrl;`
    * `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "insumo_base_id") private InsumoBase insumoBase;`
    * `@Column(nullable = false, columnDefinition = "boolean default true") private boolean activo = true;`

### 2.2. Repositorios (`com.analista.mzsublimaciones.Repository`)

* **`InsumoBaseRepository extends JpaRepository<InsumoBase, Long>`:**
  * `@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select i from InsumoBase i where i.id = :id") Optional<InsumoBase> findByIdForUpdate(@Param("id") Long id);`
  * `List<InsumoBase> findByActivoTrueOrderByNombreAsc();`
  * `List<InsumoBase> findByActivoTrueAndEsConsumibleTrueOrderByNombreAsc();`
  * `List<InsumoBase> findByActivoTrueAndStockActualLessThanOrderByStockActualAsc(int threshold);`
  * `@Query("select i from InsumoBase i where i.activo = true and i.stockActual >= 0 and i.stockActual <= i.stockMinimo order by i.stockActual asc") List<InsumoBase> findActivosBajoMinimo();`
* **`MovimientoStockRepository extends JpaRepository<MovimientoStock, Long>`:**
  * `List<MovimientoStock> findByInsumoBaseIdOrderByFechaDesc(Long insumoBaseId);`
* **`TarifaEstampadoRepository extends JpaRepository<TarifaEstampado, Long>`:**
  * `List<TarifaEstampado> findByActivoTrueOrderByTecnicaAscIdAsc();`
  * `List<TarifaEstampado> findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado tecnica);`
  * `boolean existsByTecnicaAndNombreEstampaIgnoreCase(TecnicaEstampado tecnica, String nombreEstampa);`
  * `boolean existsByTecnicaAndNombreEstampaIgnoreCaseAndIdNot(TecnicaEstampado tecnica, String nombreEstampa, Long id);`
* **`ProductoRepository` (ampliación):**
  * `List<Producto> findByActivoTrueOrderByNombreAsc();`
  * `@Query(...) List<Producto> findCatalogoPublico(@Param("categoria") CategoriaProducto categoria, @Param("tipo") TipoProducto tipo);` (filtra `p.activo = true and p.publicado = true`, y si `categoria`/`tipo` no son nulos filtra por ambos).

### 2.3. DTOs (`com.analista.mzsublimaciones.Dto`)

* `InsumoBaseRequest(String nombre, CategoriaInsumo categoria, String talle, String color, Integer stockActual, Integer stockMinimo, BigDecimal costoUnitario, Boolean esConsumible, Boolean activo)`
* `InsumoBaseResponse(Long id, String nombre, CategoriaInsumo categoria, String talle, String color, int stockActual, int stockMinimo, BigDecimal costoUnitario, boolean esConsumible, boolean activo)`
* `InsumoConsumibleDto(Long id, String nombre, String talle, String color, int stockActual, int stockMinimo)` *(sin `costoUnitario`)*
* `ConsumoInsumoRequest(Integer cantidad, String motivo)`
* `ReposicionInsumoRequest(Integer cantidad, String motivo)`
* `MovimientoStockResponse(Long id, Long insumoBaseId, TipoMovimientoStock tipo, int cantidadDelta, int stockResultante, String motivo, String usuarioEmail, LocalDateTime fecha)`
* `AlertasStockResponse(List<InsumoBaseResponse> requierenReposicion, List<InsumoBaseResponse> bajoMinimo)`
* `TarifaEstampadoRequest(TecnicaEstampado tecnica, String nombreEstampa, String medidaCm, Integer entranPorMetro, BigDecimal costoInsumoTotal, BigDecimal precioTramo1, BigDecimal precioTramo2, BigDecimal precioTramo3, Boolean activo)`
* `TarifaEstampadoAdminDto(Long id, TecnicaEstampado tecnica, String nombreEstampa, String medidaCm, Integer entranPorMetro, BigDecimal costoInsumoTotal, BigDecimal precioTramo1, BigDecimal precioTramo2, BigDecimal precioTramo3, boolean activo)`
* `TarifaPublicaDto(Long id, TecnicaEstampado tecnica, String nombreEstampa, String medidaCm, Integer entranPorMetro, BigDecimal precioTramo1, BigDecimal precioTramo2, BigDecimal precioTramo3)` *(sin `costoInsumoTotal`)*
* `ProductoAdminRequest(String nombre, String descripcion, TipoProducto tipo, CategoriaProducto categoriaComercial, TecnicaEstampado tecnicaDefault, BigDecimal precioFijo, BigDecimal costoFijo, Long insumoBaseId, Boolean publicado, Boolean activo)`
* `ProductoAdminResponse(Integer id, String nombre, String descripcion, TipoProducto tipo, CategoriaProducto categoriaComercial, TecnicaEstampado tecnicaDefault, BigDecimal precioFijo, BigDecimal costoFijo, String imagenPortadaUrl, Long insumoBaseId, boolean publicado, boolean activo)`
* `ProductoPublicDto` (agrega `tipo`, `categoriaComercial`, `tecnicaDefault`, `precioFijo`, `imagenPortadaUrl`, `insumoBaseId`, `disponibleBajoProduccion` manteniendo campos legados).

### 2.4. Servicios y Controladores

* **`InsumoBaseService`:** `listarTodos()`, `listarConsumibles()`, `obtenerPorId(Long)`, `crear(InsumoBaseRequest)`, `actualizar(Long, InsumoBaseRequest)`, `desactivar(Long)`, `registrarReposicion(Long, ReposicionInsumoRequest, String usuarioEmail)`, `registrarBajaConsumible(Long, ConsumoInsumoRequest, String usuarioEmail)`, `listarMovimientos(Long)`, `obtenerAlertas()`.
* **`TarifaEstampadoService`:** `listarTodasAdmin()`, `listarPublicas(TecnicaEstampado tecnicaNullable)`, `crear(TarifaEstampadoRequest)`, `actualizar(Long, TarifaEstampadoRequest)`, `desactivar(Long)`.
* **`CatalogoProductoService`:** `listarAdmin()`, `obtenerAdmin(Integer)`, `crearAdmin(ProductoAdminRequest)`, `actualizarAdmin(Integer, ProductoAdminRequest)`, `desactivarAdmin(Integer)`, `actualizarPortada(Integer, MultipartFile)`, `listarCatalogoPublico(CategoriaProducto, TipoProducto)`.
* **Controladores REST:**
  * `InsumoBaseController` (`/api/insumos-base`)
  * `TarifaEstampadoController` (`/api/admin/tarifas` y `/api/publico/tarifas`)
  * `AdminProductoController` (`/api/admin/productos`)
  * `PublicProductoController` (extiende `GET /api/publico/productos` con `?categoria` y `?tipo` opcionales).

---

## 3. Matriz de Trazabilidad ATDD $\leftrightarrow$ JUnit 5 (AAA)

| Escenario Gherkin | Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :--- | :---: | :--- | :--- |
| Alta y reposición `InsumoBase` | CA-02, RN-01 | `InsumoBaseServiceTest` | `shouldCreateInsumoAndRegisterReposicionMovement_whenValidRequestProvided()` |
| Baja manual consumible `EMPLEADO` | CA-03, RN-03 | `InsumoBaseServiceTest` | `shouldDeductStockAndSaveMovement_whenEmployeeLogsConsumableUsage()` |
| Rechazo 409 insumo no consumible | CA-03, RN-03 | `InsumoBaseServiceTest` | `shouldThrowConflict_whenRegisteringConsumptionOnNonConsumableInsumo()` |
| Validaciones 400 en baja consumible | CA-03 | `InsumoBaseServiceTest` | `shouldThrowBadRequest_whenConsumptionRequestIsInvalid(int, String, String)` |
| Clasificación alertas `< 0` vs `<=` | CA-04, RN-02, RN-04 | `InsumoBaseServiceTest` | `shouldClassifyNegativeAndLowStockSeparately_whenFetchingAlerts()` |
| Seed oficial 3.4 A y 3.4 B (`V2`) | CA-01, RN-01 | `TarifaEstampadoServiceTest` | `shouldExposeOfficialSublimacionAndDtfSeedRates_whenSeeded()` *(y verificación integración)* |
| Alta tarifa Sublimación válida | CA-05, RN-05 | `TarifaEstampadoServiceTest` | `shouldCreateSublimacionRate_whenTiersAreDescendingAndValid()` |
| Validaciones 400 tarifas | CA-05, RN-05 | `TarifaEstampadoServiceTest` | `shouldRejectRateWithBadRequest_whenValidationFails(String, String, String, String, String, Integer, String)` |
| Duplicado 409 `(tecnica, nombre)` | CA-05 | `TarifaEstampadoServiceTest` | `shouldRejectDuplicateRateWithConflict_whenTechniqueAndNameExist()` |
| Tarifas públicas sin costo | CA-05, RN-06 | `PublicCatalogoControllerTest` | `shouldReturnActivePublicRatesWithoutInternalCost_whenFilteredByTechnique()` |
| Portada PNG válida a S3/Local público | CA-06, RN-07 | `CatalogoProductoServiceTest` | `shouldUploadPublicCoverAndDeletePreviousKey_whenValidPngUploaded()` |
| Portada inválida 400 (vacío/mime/5MB) | CA-06, RN-07 | `CatalogoProductoServiceTest` | `shouldRejectCoverUploadWithBadRequest_whenFileIsInvalid(String)` |
| Catálogo filtrable + bajo producción | CA-07, RN-06 | `CatalogoProductoServiceTest` | `shouldFilterPublicCatalogAndFlagBajoProduccion_whenStockIsZeroOrNegative()` |
| Catálogo público sin `costoFijo` | CA-07, RN-06 | `PublicCatalogoControllerTest` | `shouldFilterPublicProductsAndOmitInternalFields_whenQueryParamsProvided()` |
| Matriz RBAC `M02` + cero costos `EMPLEADO` | RNF01, RN-06 | `SecurityAccessTest` | `shouldEnforceM02RoleAccessAndHideCostsFromEmpleado_whenRequested(...)` |
