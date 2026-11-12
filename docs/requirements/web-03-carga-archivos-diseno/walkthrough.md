# Guía de Verificación y Walkthrough de Aceptación — [WEB-03]

**Módulo:** Carga, Validación y Limpieza de Archivos de Diseño (`web-03-carga-archivos-diseno`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-03-carga-archivos-diseno/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-03-carga-archivos-diseno/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-03-carga-archivos-diseno/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio / Regla | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Validación de imagen PNG real, sanitización de nombre y almacenamiento externo. | `DisenoServiceTest.shouldSaveValidatedPngAndSanitizeFilename_whenPngIsValid` | ✅ Verificado |
| **CA-02** | Validación y carga pública de PDF con encabezado mágico `%PDF-`. | `DisenoServiceTest.shouldSavePdfDesign_whenMagicHeaderIsValid` | ✅ Verificado |
| **RN-01** | Rechazo `400 BAD_REQUEST` cuando el archivo falso no coincide con PNG, JPEG ni PDF. | `DisenoServiceTest.shouldRejectFileWithBadRequest_whenContentIsNotValidImageOrPdf` *(Parametrizado x2)* | ✅ Verificado |
| **CA-04** | Purga física de diseños vencidos (+7 días) y limpieza de fotos heredadas. | `DisenoServiceTest.shouldDeleteExpiredStorageFilesAndKeepMetadata_whenDesignsAreExpired`, `shouldClearLegacyPhotoDesign_whenOrderEnteredProductionOverSevenDaysAgo` | ✅ Verificado |
| **CA-03** | Descarga de diseño por clave (`200 OK`, `404 Not Found`, `400 Bad Request`). | `DisenoUploadControllerTest.shouldReturnOkWithBytesAndPngContentType_whenDesignExists`, `shouldReturnNotFound_whenDesignFileDoesNotExist`, `shouldReturnBadRequest_whenStorageKeyIsInvalid` | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=DisenoServiceTest,DisenoUploadControllerTest"
```

### Salida Observada en Suite Completa (`./mvnw.cmd test`)

```text
[INFO] Running com.analista.mzsublimaciones.DisenoServiceTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.analista.mzsublimaciones.DisenoUploadControllerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
```
