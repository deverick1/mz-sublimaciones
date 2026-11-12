# Guía de Verificación y Walkthrough de Aceptación — [STK-01]

**Módulo:** Control de Stock, Etiquetas y Variantes (`stk-01-control-stock-variantes`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/stk-01-control-stock-variantes/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/stk-01-control-stock-variantes/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/stk-01-control-stock-variantes/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio / Regla | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Almacenamiento de categoría, valores iniciales y publicación de producto nuevo. | `InsumoCategoryTest.shouldStoreCategory_whenSetOnProduct`, `shouldSetPublishedTrueAndCreationDate_whenNewProductIsInstantiated`, `shouldSaveAndPublishProduct_whenPublishInStoreIsTrueAndStockIsPositive` | ✅ Verificado |
| **CA-02** | Sincronización de etiquetas `personalizable`, `basico`, `disenoListo`, `remera`, `taza`. | `InsumoCategoryTest.shouldSaveProductWithCustomAndBasicTags_whenFlagsAreProvided`, `shouldSynchronizeTshirtAndMugTags_whenSavingProduct` | ✅ Verificado |
| **RN-01** | Rechazo cuando todas las etiquetas explícitas son `false`. | `InsumoCategoryTest.shouldThrowIllegalArgumentException_whenAllCategoryTagsAreFalse` | ✅ Verificado |
| **RN-02** | Protección ante publicación sin stock (`stock <= 0`). | `PublicacionInsumoTest.shouldNotPublishProduct_whenStockIsZeroDespitePublishFlagTrue` | ✅ Verificado |
| **RN-03** | Preservación del estado `publicado` en guardados parciales (`publicarEnTienda == null`). | `PublicacionInsumoTest.shouldKeepProductPublished_whenPartialUpdateHasNullPublishFlag`, `shouldUpdateProductPriceAndKeepPublished_whenPublishFlagIsNull` | ✅ Verificado |
| **RN-04** | Despublicación explícita (`publicarEnTienda == false`). | `PublicacionInsumoTest.shouldUnpublishProduct_whenPublishFlagIsFalse` | ✅ Verificado |
| **CA-03** | Creación de variantes por color con fotografía asociada. | `PublicacionInsumoTest.shouldCreateColorVariants_whenPhotosByColorAreProvided` | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=InsumoCategoryTest,PublicacionInsumoTest"
```

### Salida Observada en Terminal

```text
[INFO] Running com.analista.mzsublimaciones.InsumoCategoryTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.analista.mzsublimaciones.PublicacionInsumoTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
