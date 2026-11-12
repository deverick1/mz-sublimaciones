# Especificación ATDD y Contratos de Prueba — [WEB-03]

**Módulo:** Carga, Validación y Limpieza de Archivos de Diseño (`web-03-carga-archivos-diseno`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [WEB-03] Validación, Almacenamiento y Purga de Archivos de Diseño
  Como Cliente o Empleado de MZ Sublimaciones
  Quiero que los diseños cargados sean validados por su firma binaria y purgados tras vencer
  Para garantizar seguridad en los archivos y disponibilidad de espacio en disco

  @happy-path @png
  Escenario: Validación y guardado de imagen PNG real con sanitización de nombre
    Dado que se adjunta una imagen PNG válida llamada "arte final.png"
    Cuando el servicio valida y guarda el diseño
    Entonces almacena el archivo en DisenoStorage y sanitiza el nombre a "arte_final.png"

  @happy-path @pdf
  Escenario: Carga pública exitosa de archivo PDF con encabezado %PDF-
    Dado que se sube un archivo PDF con encabezado mágico "%PDF-1.4"
    Cuando se invoca subirDisenoPublico
    Entonces se guarda con extensión ".pdf" y se retorna su clave de almacenamiento

  @happy-path @limpieza
  Escenario: Eliminación física de diseños vencidos y limpieza de fotos heredadas
    Dado que existen diseños expirados y pedidos con fotoDiseno heredada de hace más de 7 días
    Cuando se ejecuta eliminarDisenosVencidos
    Entonces se elimina el archivo físico conservando la metadata y se limpia fotoDiseno

  @edge-case @firma-invalida
  Esquema del escenario: Rechazo de archivo con contenido fraudulento no coincidente con PNG, JPEG ni PDF
    Dado que se recibe un archivo "<nombre>" con tipo "<mime>" y contenido "<contenido>"
    Cuando se intenta validar o subir el diseño
    Entonces el sistema lanza ResponseStatusException 400 BAD_REQUEST con mensaje "Los diseños deben ser archivos PNG, JPEG o PDF válidos."

    Ejemplos:
      | nombre      | mime            | contenido       |
      | payload.png | image/png       | not an image    |
      | falso.pdf   | application/pdf | esto no es pdf  |

  @controller @descarga
  Escenario: Descarga de diseño existente y manejo de errores 404 y 400
    Cuando se solicita GET /api/disenos/{clave}
    Entonces devuelve 200 OK si existe, 404 NOT_FOUND si no existe y 400 BAD_REQUEST si la clave es inválida
```

---

## 2. Matriz de Trazabilidad ATDD -> Tests Unitarios (AAA)

| Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- |
| **CA-01** | `DisenoServiceTest` | `shouldSaveValidatedPngAndSanitizeFilename_whenPngIsValid()` |
| **CA-02** | `DisenoServiceTest` | `shouldSavePdfDesign_whenMagicHeaderIsValid()` |
| **RN-01** | `DisenoServiceTest` | `shouldRejectFileWithBadRequest_whenContentIsNotValidImageOrPdf(String filename, String mimeType, String payload)` *(`@ParameterizedTest` `@CsvSource`)* |
| **CA-04** | `DisenoServiceTest` | `shouldDeleteExpiredStorageFilesAndKeepMetadata_whenDesignsAreExpired()` |
| **CA-04** | `DisenoServiceTest` | `shouldClearLegacyPhotoDesign_whenOrderEnteredProductionOverSevenDaysAgo()` |
| **CA-03** | `DisenoUploadControllerTest` | `shouldReturnOkWithBytesAndPngContentType_whenDesignExists()` |
| **CA-03** | `DisenoUploadControllerTest` | `shouldReturnNotFound_whenDesignFileDoesNotExist()` |
| **CA-03** | `DisenoUploadControllerTest` | `shouldReturnBadRequest_whenStorageKeyIsInvalid()` |
