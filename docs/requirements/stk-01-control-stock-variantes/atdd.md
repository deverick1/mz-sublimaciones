# Especificación ATDD y Contratos de Prueba — [STK-01]

**Módulo:** Control de Stock, Etiquetas y Variantes (`stk-01-control-stock-variantes`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [STK-01] Gestión Unificada de Stock, Etiquetas y Variantes
  Como Administrador de MZ Sublimaciones
  Quiero registrar y actualizar productos con etiquetas, variantes por color y reglas de publicación
  Para garantizar la consistencia entre el inventario y la tienda pública

  # ============================================================================
  # CAMINOS FELICES (HAPPY PATHS)
  # ============================================================================

  @happy-path @producto @publicacion
  Escenario: Creación de producto publicado con stock y categoría válidos
    Cuando el administrador guarda el insumo "Taza premium" con stock 12, categoría "Tazas" y publicarEnTienda verdadero
    Entonces el producto se persiste con nombre "Taza premium", stock 12 y publicado verdadero

  @happy-path @etiquetas
  Escenario: Sincronización de etiquetas personalizable, básico, remera y taza
    Cuando el administrador guarda un producto con etiquetas personalizable=true, remera=true y taza=false
    Entonces las banderas persistidas reflejan exactamente esa configuración

  @happy-path @variantes
  Escenario: Creación automática de variantes de producto al enviar fotos por color
    Cuando el administrador guarda el producto "Taza premium" con fotos para los colores "BLANCO", "NEGRO" y "GRIS"
    Entonces el producto persiste 3 variantes asociadas con su respectiva fotografía por color

  @happy-path @actualizacion-parcial
  Escenario: Actualización parcial con publicarEnTienda nulo conserva estado publicado y sincroniza precio
    Dado que el producto ID 7 está publicado con precio 1800.00
    Cuando se actualiza con precio 2500.00 y publicarEnTienda nulo
    Entonces el producto mantiene publicado=true y actualiza su precio a 2500.00

  # ============================================================================
  # CASOS DE BORDE Y REGLAS DE NEGOCIO (EDGE CASES)
  # ============================================================================

  @edge-case @etiquetas-vacias
  Escenario: Rechazo cuando todas las etiquetas de clasificación son falsas
    Cuando el administrador intenta guardar un producto con personalizable=false, basico=false y disenoListo=false
    Entonces el sistema lanza IllegalArgumentException con mensaje "Debe seleccionar al menos una etiqueta para el producto"

  @edge-case @sin-stock
  Escenario: Impedimento de publicación pública cuando el stock es cero
    Cuando el administrador intenta guardar "Taza premium" con stock 0 y publicarEnTienda=true
    Entonces el producto se guarda con publicado=false

  @edge-case @despublicacion
  Escenario: Despublicación explícita del catálogo
    Dado que el producto ID 7 está publicado
    Cuando el administrador lo actualiza con publicarEnTienda=false
    Entonces el producto queda con publicado=false
```

---

## 2. Matriz de Trazabilidad ATDD -> Tests Unitarios (AAA)

| Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- |
| **CA-01** | `InsumoCategoryTest` | `shouldStoreCategory_whenSetOnProduct()` |
| **CA-01** | `InsumoCategoryTest` | `shouldSetPublishedTrueAndCreationDate_whenNewProductIsInstantiated()` |
| **CA-01, CA-04** | `InsumoCategoryTest` | `shouldSaveAndPublishProduct_whenPublishInStoreIsTrueAndStockIsPositive()` |
| **RN-01** | `InsumoCategoryTest` | `shouldThrowIllegalArgumentException_whenAllCategoryTagsAreFalse()` |
| **CA-02** | `InsumoCategoryTest` | `shouldSaveProductWithCustomAndBasicTags_whenFlagsAreProvided()` |
| **CA-02** | `InsumoCategoryTest` | `shouldSynchronizeTshirtAndMugTags_whenSavingProduct()` |
| **RN-03** | `PublicacionInsumoTest` | `shouldKeepProductPublished_whenPartialUpdateHasNullPublishFlag()` |
| **RN-03** | `PublicacionInsumoTest` | `shouldUpdateProductPriceAndKeepPublished_whenPublishFlagIsNull()` |
| **RN-04** | `PublicacionInsumoTest` | `shouldUnpublishProduct_whenPublishFlagIsFalse()` |
| **RN-02** | `PublicacionInsumoTest` | `shouldNotPublishProduct_whenStockIsZeroDespitePublishFlagTrue()` |
| **CA-03** | `PublicacionInsumoTest` | `shouldCreateColorVariants_whenPhotosByColorAreProvided()` |
