# Plan de Implementación y Refactorización TDD — [SEG-01] Seguridad y Vistas

**Módulo:** Control de Acceso por Roles y Renderizado de Vistas (`seg-01-control-acceso-roles`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/seg-01-control-acceso-roles/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/seg-01-control-acceso-roles/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist`

---

## 1. Análisis de Brecha en Pruebas (Test Gap Analysis)

| Clase de Prueba | Desviaciones Detectadas | Refactorización Planificada |
| :--- | :--- | :--- |
| [`SecurityAccessTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java) | Encadena 5 llamadas `mockMvc.perform()` por método sin bloques AAA ni parametrización. | Parametrizar las 4 matrices de seguridad (`@ValueSource` y `@CsvSource`) de modo que cada ejecución valide un único endpoint con `// ARRANGE`, `// ACT`, `// ASSERT`. |
| [`ViewRenderingTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) | Método `testRenderAllViews()` genérico encadenando 7 peticiones en un solo test. | Transformar a `@ParameterizedTest` con `@ValueSource(strings = ...)` y nombre `shouldRenderViewWithOkStatus_whenRouteIsRequested(String route)`. |

---

## 2. Fases de Ejecución TDD (Pendiente de Aprobación)

1. Refactorizar `SecurityAccessTest.java` y `ViewRenderingTest.java`.
2. Ejecutar `./mvnw.cmd test "-Dtest=SecurityAccessTest,ViewRenderingTest"`.
3. Generar `docs/requirements/seg-01-control-acceso-roles/walkthrough.md`.
