# Plan de Implementación y Refactorización TDD — [WEB-01] Precios Mayoristas

**Módulo:** Algoritmo de Precios Mayorista / Minorista (`web-01-catalogo-precios-mayoristas`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-01-catalogo-precios-mayoristas/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-01-catalogo-precios-mayoristas/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist`

---

## 1. Análisis de Brecha en [`ProductoPrecioTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ProductoPrecioTest.java)

| Desviación Detectada | Solución Planificada |
| :--- | :--- |
| Repite aserciones múltiples en cada test y muta el objeto `producto` entre asertos (líneas 39-42). | Convertir los 3 métodos en `@ParameterizedTest` puros con un único `// ARRANGE`, `// ACT`, `// ASSERT` por caso (`@ValueSource` y `@NullSource`). |
| Nombres en español mixto y sin estructura AAA. | Renombrar a `shouldReturnRetailPrice_when...` / `shouldReturnWholesalePrice_when...`. |

---

## 2. Fases de Ejecución TDD (Pendiente de Aprobación)

1. Refactorizar `ProductoPrecioTest.java` a `@ParameterizedTest` bajo AAA.
2. Ejecutar `./mvnw.cmd test "-Dtest=ProductoPrecioTest"` verificando 100% en verde.
3. Crear `docs/requirements/web-01-catalogo-precios-mayoristas/walkthrough.md`.
