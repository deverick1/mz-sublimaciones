# Plan de Implementación y Refactorización TDD — [STK-01] Control de Stock y Variantes

**Módulo:** Control de Stock, Etiquetas y Variantes (`stk-01-control-stock-variantes`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/stk-01-control-stock-variantes/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/stk-01-control-stock-variantes/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist`

---

## 1. Análisis de Brecha en Pruebas (Test Gap Analysis)

| Clase de Prueba | Desviaciones Detectadas | Refactorización Planificada |
| :--- | :--- | :--- |
| [`InsumoCategoryTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/InsumoCategoryTest.java) | 1. No usa `@BeforeEach` (duplica `mock(ProductoRepository.class)` e `InsumoService` en 4 tests).<br>2. Sin bloques AAA ni nomenclatura `should..._when...`.<br>3. `assertThrows(IllegalArgumentException.class)` no verifica el mensaje exacto de **RN-01**. | 1. Extraer creación de mock y servicio a `@BeforeEach`.<br>2. Estructurar con `// ARRANGE`, `// ACT`, `// ASSERT` y nombres en inglés.<br>3. Validar `"Debe seleccionar al menos una etiqueta para el producto"` en `assertThrows`. |
| [`PublicacionInsumoTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicacionInsumoTest.java) | 1. El helper `productoGuardado()` ejecuta `verify(productoRepository).save(captor.capture())` dentro del bloque de aserciones, ocultando la separación `ACT` vs `ASSERT`.<br>2. Sin bloques AAA ni nomenclatura `should..._when...`. | 1. Hacer explícita la captura y verificación en `// ASSERT`.<br>2. Aplicar `// ARRANGE`, `// ACT`, `// ASSERT` y nombres `should..._when...`. |

---

## 2. Fases de Ejecución TDD (Pendiente de Aprobación)

1. **Fase RED / Refactor de Tests:**
   - Refactorizar `InsumoCategoryTest.java` y `PublicacionInsumoTest.java` aplicando aislamiento en `@BeforeEach`, estructura AAA y validación de mensajes en excepciones.
2. **Fase GREEN:**
   - Ejecutar `./mvnw.cmd test "-Dtest=InsumoCategoryTest,PublicacionInsumoTest"` y verificar 100% en verde.
3. **Fase REFACTOR & Cierre:**
   - Generar `docs/requirements/stk-01-control-stock-variantes/walkthrough.md`.
