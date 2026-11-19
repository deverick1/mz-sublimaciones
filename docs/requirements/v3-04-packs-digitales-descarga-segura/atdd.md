# Especificación ATDD y Contratos de Prueba — [M04] Packs Digitales (`.rar`/`.zip`/`.pdf`) & Descarga Segura Anti-IDOR

**Módulo:** `M04` (`v3-04-packs-digitales-descarga-segura`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M04] Packs Digitales (.rar/.zip/.pdf) y Descarga Segura Anti-IDOR
  Como Administrador y Cliente de MZ Sublimaciones
  Quiero administrar packs digitales privados por streaming y habilitar su descarga segura solo tras saldar el 100%
  Para vender productos digitales pesados sin fugas de seguridad, IDOR ni buffering excesivo en RAM

  # ============================================================================
  # BLOQUE A: CRUD EXCLUSIVO ADMIN Y SUBIDA STREAMING DE PACKS DIGITALES
  # ============================================================================

  @happy-path @admin @packs-digitales
  Escenario: Alta y edición de Pack Digital con precio libre en BigDecimal y baja lógica conservando archivo
    Cuando el ADMIN crea un pack digital "Mega Pack Sublimación Escolar" precio 8500.00 costoFijo 0.00
    Entonces el producto se persiste con tipo DIGITAL_PACK, categoriaComercial DIGITAL, publicado falso y activo verdadero
    Y cuando el ADMIN sube el archivo "escolar.rar" y actualiza publicado a verdadero
    Entonces el pack queda publicado en el catálogo con precioFijo 8500.00 y tieneArchivoDigital verdadero
    Y cuando el ADMIN elimina lógicamente el pack (DELETE)
    Entonces activo y publicado pasan a falso pero archivoDigitalKey permanece intacto en Object Storage para compradores previos

  @edge-case @admin @publicacion
  Escenario: Bloqueo 409 Conflict al intentar publicar un pack digital sin archivo adjunto
    Dado que existe un pack digital activo id 20 sin archivoDigitalKey cargado
    Cuando el ADMIN solicita crear o actualizar el pack con publicado igual a verdadero
    Entonces el servicio responde HTTP 409 CONFLICT con mensaje "No se puede publicar un pack digital sin archivo adjunto"

  @edge-case @param @admin @validacion
  Esquema del escenario: Validaciones de entrada y tipo de producto en PackDigitalAdminService
    Cuando el ADMIN ejecuta una operación inválida "<caso>"
    Entonces el servicio lanza ResponseStatusException con código <http_status> y mensaje "<mensaje>"

    Ejemplos:
      | caso                                | http_status | mensaje                                              |
      | nombre nulo o vacío                 | 400         | El nombre del pack digital es obligatorio            |
      | precio nulo o menor o igual a cero  | 400         | El precio del pack digital debe ser mayor a cero     |
      | costo fijo negativo                 | 400         | El costo del pack digital no puede ser negativo      |
      | pack inexistente                    | 404         | Pack digital no encontrado                           |
      | producto físico no es DIGITAL_PACK  | 404         | Pack digital no encontrado                           |

  @happy-path @param @streaming @packs-digitales
  Esquema del escenario: Subida por streaming de archivos RAR4, RAR5, ZIP y PDF a ObjectStorageService privado
    Dado que existe un pack digital activo id 30
    Y un archivo válido "<nombre_archivo>" con firma mágica "<formato>"
    Cuando el ADMIN lo sube a POST "/api/admin/packs-digitales/30/archivo"
    Entonces ObjectStorageService.upload es invocado con StorageVisibility.PRIVATE, carpeta "packs-digitales" y Content-Type "<mime>"
    Y el pack registra archivoDigitalKey bajo "private/packs-digitales/", nombre sanitizado y tamaño en bytes
    Y si existía una clave previa en "private/packs-digitales/" se ejecuta ObjectStorageService.deleteIfExists sobre la anterior

    Ejemplos:
      | nombre_archivo     | formato | mime                      |
      | pack fiestas.rar   | RAR4    | application/vnd.rar       |
      | pack fuentes.rar   | RAR5    | application/vnd.rar       |
      | vectores 2026.zip  | ZIP     | application/zip           |
      | moldes cajas.pdf   | PDF     | application/pdf           |

  @edge-case @param @streaming @validacion
  Esquema del escenario: Rechazo de archivos vacíos, extensiones prohibidas o magic bytes falsos sin invocar storage
    Cuando el ADMIN intenta subir al pack id 30 un archivo con defecto "<defecto>"
    Entonces el servicio responde HTTP 400 BAD_REQUEST con mensaje "<mensaje>"
    Y nunca invoca ObjectStorageService.upload

    Ejemplos:
      | defecto                     | mensaje                                                             |
      | archivo vacío               | El archivo del pack digital es obligatorio                          |
      | extensión no permitida png  | Solo se admiten packs en formato .rar, .zip o .pdf                  |
      | texto plano renombrado .rar | El archivo del pack debe ser un RAR, ZIP o PDF válido               |
      | payload falso .zip          | El archivo del pack debe ser un RAR, ZIP o PDF válido               |

  # ============================================================================
  # BLOQUE B: DESCARGA SEGURA ANTI-IDOR, REGLA 50%/100% Y RBAC
  # ============================================================================

  @happy-path @descarga @streaming @cookie
  Escenario: Descarga segura streaming con cookie HttpOnly cuando pertenece al comprador y el saldo es 0.00
    Dado que existe el cliente "ana@correo.com" (usuario id 100) dueño del PedidoItem id 55 de tipo DIGITAL_PACK
    Y el pedido está "Pagado" con saldoRestante 0.00 y detalle.descargaHabilitada verdadero
    Y el binario existe en ObjectStorage bajo "private/packs-digitales/escolar.rar"
    Cuando "ana@correo.com" invoca GET "/cliente/packs/descargar/55" enviando cookie HttpOnly MZ_AUTH_TOKEN
    Entonces el controlador responde HTTP 200 OK con StreamingResponseBody de los bytes del pack
    Y los encabezados incluyen Content-Disposition attachment, Cache-Control no-store y X-Content-Type-Options nosniff
    Y PedidoItem.descargasRealizadas se incrementa en 1 y ultimaDescargaEn queda registrada

  @happy-path @descarga @baja-logica
  Escenario: Comprador conserva derecho a descargar aunque ADMIN haya dado de baja lógica el pack
    Dado un PedidoItem saldado al 100% de "ana@correo.com" asociado a un pack DIGITAL_PACK con activo igual a falso
    Cuando "ana@correo.com" solicita la descarga del PedidoItem
    Entonces la descarga procede con HTTP 200 OK y transfiere el archivo desde Object Storage

  @seguridad @anti-idor @descarga
  Escenario: Rechazo 403 Forbidden cuando otro cliente intenta descargar un PedidoItem ajeno (Anti-IDOR)
    Dado que el PedidoItem id 55 pertenece a "ana@correo.com" (usuario id 100) y está pagado al 100%
    Cuando otro cliente autenticado "intrudo@correo.com" (usuario id 200) solicita GET "/cliente/packs/descargar/55"
    Entonces el sistema responde HTTP 403 FORBIDDEN con mensaje "No tenés permiso para descargar este pack digital"
    Y nunca invoca ObjectStorageService.openStream

  @edge-case @param @saldo @descarga
  Esquema del escenario: Bloqueo 409 Conflict mientras saldo_pendiente > 0.00 (Seña 50%) o descarga deshabilitada
    Dado un PedidoItem digital perteneciente a "ana@correo.com" en condición "<condicion>"
    Cuando "ana@correo.com" intenta descargarlo en GET "/cliente/packs/descargar/{id}"
    Entonces el sistema responde HTTP 409 CONFLICT con mensaje "La descarga se habilita únicamente al saldar el 100% del pedido"
    Y nunca invoca ObjectStorageService.openStream

    Ejemplos:
      | condicion                                           |
      | pedido señado al 50% (saldoRestante > 0)            |
      | saldoRestante 0 pero descargaHabilitada en falso    |
      | pedido cancelado                                    |

  @happy-path @descarga @desbloqueo
  Escenario: Desbloqueo automático al pasar el pedido señado del 50% al 100% saldado
    Dado un PedidoItem digital inicialmente señado al 50% que respondía HTTP 409 CONFLICT al descargar
    Cuando el saldoRestante pasa a 0.00 y descargaHabilitada pasa a verdadero
    Entonces la siguiente solicitud de descarga del cliente propietario responde HTTP 200 OK

  @seguridad @rbac @m04
  Escenario: Matriz de autorización RBAC sobre endpoints administrativos y de descarga de packs
    Cuando se consultan los endpoints de M04 con distintos roles:
      | Endpoint                              | Anónimo | EMPLEADO | CLIENTE | ADMIN |
      | GET /api/admin/packs-digitales        | 401     | 403      | 403     | 200   |
      | GET /api/cliente/descargas            | 401     | 403      | 200     | 200   |
      | GET /cliente/packs/descargar/999999   | 401     | 403      | 404     | 404   |

  # ============================================================================
  # BLOQUE C: API MIS DESCARGAS Y CERO FUGA EN DTOs
  # ============================================================================

  @happy-path @seguridad @cliente-descargas
  Escenario: GET /api/cliente/descargas diferencia packs señados 50% vs disponibles sin exponer claves ni costos
    Dado que "ana@correo.com" posee un pack señado al 50% (saldo 4250.00) y un pack saldado 100% (saldo 0.00)
    Cuando consulta GET "/api/cliente/descargas"
    Entonces el sistema retorna HTTP 200 OK con exactamente sus 2 ítems (excluyendo cancelados o de terceros)
    Y el pack señado indica descargaHabilitada falso, saldoPendiente 4250.00 y descargaUrl nulo
    Y el pack saldado indica descargaHabilitada verdadero, saldoPendiente 0.00 y descargaUrl "/cliente/packs/descargar/{detalleId}"
    Y la respuesta JSON NO contiene los atributos "archivoDigitalKey" ni "costoFijo"
```

---

## 2. Contratos de Interfaz Java y Excepciones

### 2.1. Evolución de Entidades y Repositorio
* **`Producto.java`** (campos aditivos a los creados en `M02`):
  ```java
  @Column(name = "archivo_digital_nombre", length = 255)
  private String archivoDigitalNombre;

  @Column(name = "archivo_digital_content_type", length = 120)
  private String archivoDigitalContentType;

  @Column(name = "archivo_digital_tamano_bytes")
  private Long archivoDigitalTamanoBytes;
  ```
* **`PedidoItem.java`**:
  ```java
  @Column(name = "descarga_habilitada", nullable = false)
  private boolean descargaHabilitada = false;

  @Column(name = "descargas_realizadas", nullable = false)
  private int descargasRealizadas = 0;

  @Column(name = "ultima_descarga_en")
  private LocalDateTime ultimaDescargaEn;
  ```
* **`Repository/PedidoItemRepository.java`**:
  ```java
  public interface PedidoItemRepository extends JpaRepository<PedidoItem, Integer> {
      List<PedidoItem> findByPedidoClienteIdOrderByIdDesc(int clienteId);
  }
  ```

### 2.2. DTOs (`com.analista.mzsublimaciones.Dto`)
```java
public record PackDigitalAdminRequest(
        String nombre,
        String descripcion,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        Boolean publicado
) {}

public record PackDigitalAdminResponse(
        Integer id,
        String nombre,
        String descripcion,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        String imagenPortadaUrl,
        String archivoDigitalKey,
        String archivoDigitalNombre,
        String archivoDigitalContentType,
        Long archivoDigitalTamanoBytes,
        boolean tieneArchivoDigital,
        boolean publicado,
        boolean activo
) {}

public record ClienteDescargaDto(
        Integer detalleId,
        Integer pedidoId,
        Integer productoId,
        String nombrePack,
        String imagenPortadaUrl,
        String archivoNombre,
        Long archivoTamanoBytes,
        String estadoPedido,
        BigDecimal totalPedido,
        BigDecimal saldoPendiente,
        boolean descargaHabilitada,
        String descargaUrl,
        int descargasRealizadas
) {}
```

### 2.3. Servicios y Controladores
```java
// Service: PackDigitalAdminService
public List<PackDigitalAdminResponse> listarAdmin();
public PackDigitalAdminResponse obtenerAdmin(Integer id);
public PackDigitalAdminResponse crear(PackDigitalAdminRequest request);
public PackDigitalAdminResponse actualizar(Integer id, PackDigitalAdminRequest request);
public void desactivar(Integer id);
public PackDigitalAdminResponse subirArchivo(Integer id, MultipartFile file);
public PackDigitalAdminResponse subirPortada(Integer id, MultipartFile file);

// Service: PackDigitalDescargaService
public List<ClienteDescargaDto> listarDescargasCliente(String usuarioEmail);
public DescargaPackPreparada prepararDescargaSegura(Integer detalleId, String usuarioEmail);

public record DescargaPackPreparada(
        StoredObject storedObject,
        String nombreArchivo,
        String contentType,
        long tamanoBytes
) {}

// Controller: AdminPackDigitalController (@RequestMapping("/api/admin/packs-digitales"))
// GET "", GET "/{id}", POST "", PUT "/{id}", DELETE "/{id}", POST "/{id}/archivo", POST "/{id}/portada"

// Controller: ClientePackDescargaController
// GET "/api/cliente/descargas" -> List<ClienteDescargaDto>
// GET "/cliente/packs/descargar/{detalleId}" -> ResponseEntity<StreamingResponseBody>
```

### 2.4. Tabla de Excepciones Tipadas (`ResponseStatusException`)
| Condición | HttpStatus | Mensaje exacto esperado |
| :--- | :---: | :--- |
| Nombre vacío / Precio `<= 0` / Costo `< 0` | `400 BAD_REQUEST` | `El nombre del pack digital es obligatorio` / `El precio del pack digital debe ser mayor a cero` / `El costo del pack digital no puede ser negativo` |
| Publicar sin archivo digital adjunto | `409 CONFLICT` | `No se puede publicar un pack digital sin archivo adjunto` |
| Pack no encontrado o producto físico | `404 NOT_FOUND` | `Pack digital no encontrado` |
| Archivo vacío / extensión o firma inválida | `400 BAD_REQUEST` | `El archivo del pack digital es obligatorio` / `Solo se admiten packs en formato .rar, .zip o .pdf` / `El archivo del pack debe ser un RAR, ZIP o PDF válido` |
| Compra ajena (IDOR) | `403 FORBIDDEN` | `No tenés permiso para descargar este pack digital` |
| `PedidoItem` inexistente o archivo faltante | `404 NOT_FOUND` | `Detalle de compra no encontrado` / `El archivo del pack digital no está disponible` |
| Ítem correspondiente a producto físico | `400 BAD_REQUEST` | `El ítem solicitado no corresponde a un pack digital` |
| Pedido con saldo pendiente, cancelado o descarga bloqueada | `409 CONFLICT` | `La descarga se habilita únicamente al saldar el 100% del pedido` |

---

## 3. Matriz de Trazabilidad ATDD $\rightarrow$ Tests AAA (JUnit 5)

| Criterio / Bloque | Escenario Gherkin | Clase de Test AAA | Métodos `should[Behavior]_[WhenCondition]()` |
| :--- | :--- | :--- | :--- |
| `CA-02`, `RN-04` | Alta, edición y baja lógica conservando clave | `PackDigitalAdminServiceTest` | `shouldCreateUpdateAndSoftDeletePack_whenValidAdminRequestsProvided()` |
| `CA-02` | Publicación sin archivo $\rightarrow$ `409` | `PackDigitalAdminServiceTest` | `shouldRejectPublishWithoutDigitalFile_whenFileKeyIsMissing()` |
| `CA-02` | Validaciones de precio, nombre y tipo | `PackDigitalAdminServiceTest` | `shouldRejectInvalidPackRequest_whenValidationFails()` (`@ParameterizedTest`) |
| `CA-03`, `RN-01` | Subida streaming RAR4/RAR5/ZIP/PDF y limpieza previa | `PackDigitalAdminServiceTest` | `shouldStreamValidPackToPrivateStorageAndDeletePrevious_whenFormatMatchesMagicBytes()` (`@ParameterizedTest`) |
| `CA-03` | Rechazo archivos vacíos, extensión o firma falsa | `PackDigitalAdminServiceTest` | `shouldRejectInvalidFileExtensionOrMagicBytesWithoutUploading_whenFileIsFake()` (`@ParameterizedTest`) |
| `CA-04`, `RN-01` | Descarga streaming autorizada y auditoría +1 | `PackDigitalDescargaServiceTest` | `shouldPrepareStreamingDownloadAndAuditCount_whenOwnerAndPaidInFull()` |
| `CA-05`, `RN-04` | Descarga permitida tras baja lógica del catálogo | `PackDigitalDescargaServiceTest` | `shouldAllowDownloadForPaidOwner_whenPackWasSoftDeletedLater()` |
| `CA-04`, `RN-02` | Rechazo Anti-IDOR `403` ante otro comprador | `PackDigitalDescargaServiceTest` | `shouldThrowForbiddenAntiIdor_whenRequesterIsNotOrderOwner()` |
| `CA-04`, `CA-05`, `RN-03` | Bloqueo `409` en Seña 50% / cancelado y desbloqueo al saldar | `PackDigitalDescargaServiceTest` | `shouldBlockDownloadWhileBalancePendingAndUnlockWhenPaidInFull_whenUsingFiftyPercentDeposit()` |
| `CA-06`, `RN-06` | Listado `"Mis Descargas"` `50%` vs `100%` sin claves privadas | `PackDigitalDescargaServiceTest` | `shouldListOnlyClientDigitalPacksDifferentiatingDepositVsPaid_whenFetchingMyDownloads()` |
| `CA-04`, `CA-06`, `RNF01` | Endpoints descarga streaming + `Mis Descargas` sin fugas | `ClientePackDescargaControllerTest` | `shouldStreamPackWithSecurityHeaders_whenDownloadRequested()`, `shouldReturnMyDownloadsWithoutStorageKey_whenAuthenticated()` |
| `CA-02`, `CA-04`, `CA-06` | Matriz RBAC y cookie `HttpOnly` en descarga real | `SecurityAccessTest` | Ampliación M04 sobre `/api/admin/packs-digitales`, `/api/cliente/descargas` y `/cliente/packs/descargar/{id}` |
| `CA-07` | Render `/perfil` y sintaxis `perfil.js` | `ViewRenderingTest` | Verificación HTTP `200 OK` en `/perfil` |
