# Plan de Implementación y Refactorización TDD — [WEB-03] Archivos de Diseño

**Módulo:** Carga, Validación y Limpieza de Archivos de Diseño (`web-03-carga-archivos-diseno`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-03-carga-archivos-diseno/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-03-carga-archivos-diseno/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist`

---

## 1. Análisis de Brecha en Pruebas (Test Gap Analysis)

| Clase de Prueba | Desviaciones Detectadas | Refactorización Planificada |
| :--- | :--- | :--- |
| [`DisenoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/DisenoServiceTest.java) | 1. Sin bloques `// ARRANGE`, `// ACT`, `// ASSERT` ni nombres `should..._when...`.<br>2. Línea 72 verifica `RuntimeException.class` genérica sin validar `HttpStatus.BAD_REQUEST` ni mensaje.<br>3. Duplica lógica de validación de firma falsa para PNG y PDF. | 1. Segregar en bloques AAA con nomenclatura en inglés.<br>2. Unificar rechazos de firma falsa en un `@ParameterizedTest` (`@CsvSource`) validando `HttpStatus.BAD_REQUEST` y `"Los diseños deben ser archivos PNG, JPEG o PDF válidos."`. |
| [`DisenoUploadControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/DisenoUploadControllerTest.java) | Sin bloques `// ARRANGE`, `// ACT`, `// ASSERT` y nombres en español. | Aplicar patrón AAA estricto y nomenclatura `should..._when...`. |

---

## 2. Fases de Ejecución TDD (Pendiente de Aprobación)

1. Refactorizar `DisenoServiceTest.java` y `DisenoUploadControllerTest.java`.
2. Ejecutar `./mvnw.cmd test "-Dtest=DisenoServiceTest,DisenoUploadControllerTest"`.
3. Generar `docs/requirements/web-03-carga-archivos-diseno/walkthrough.md`.
