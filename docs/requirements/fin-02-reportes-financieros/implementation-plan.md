# Plan de Implementación y Refactorización TDD — [FIN-02] Reportes Financieros

**Módulo:** Reportes Financieros y Estadísticas de Ventas (`fin-02-reportes-financieros`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-02-reportes-financieros/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-02-reportes-financieros/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist` (Patrón AAA + Tests Parametrizados + Nomenclatura en Inglés)

---

## 1. Análisis de Brecha en Pruebas (Test Gap Analysis)

| Componente | Estado Actual | Brecha frente a `atdd-tdd-aaa-specialist` |
| :--- | :--- | :--- |
| [`ReporteServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ReporteServiceTest.java) | Posee 2 tests en español sin bloques `// ARRANGE`, `// ACT`, `// ASSERT`. | 1. Agregar bloques AAA explícitos.<br>2. Renombrar a `should[ExpectedBehavior]_[WhenSpecificCondition]()`.<br>3. Agregar test para base de datos vacía (**RN-05**).<br>4. Agregar `@ParameterizedTest` con `@NullAndEmptySource` y `@ValueSource(strings = {"   "})` para validar la agrupación bajo `"Otro"` (**RN-03**). |
| `ReporteControllerTest.java` | No existe prueba unitaria para [`ReporteController.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Controller/ReporteController.java). | Crear `ReporteControllerTest.java` con patrón AAA verificando delegación al servicio y código HTTP `200 OK`. |

---

## 2. Diagrama de Secuencia del Módulo

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Administrador
    participant Ctrl as ReporteController
    participant Svc as ReporteService
    participant PagoRepo as PagoRepository
    participant PedRepo as PedidoRepository

    Admin->>Ctrl: GET /api/reportes/financiero
    Ctrl->>Svc: generarReporteFinanciero()
    Svc->>PagoRepo: findAll()
    PagoRepo-->>Svc: List<Pago>
    Svc->>PedRepo: findAll()
    PedRepo-->>Svc: List<Pedido>
    Note over Svc: Filtra cancelados y pendiente_pago (RN-02)<br/>Calcula ingresos, señas (RN-01), saldos y series
    Svc-->>Ctrl: ReporteFinancieroDto
    Ctrl-->>Admin: 200 OK (JSON ReporteFinancieroDto)
```

---

## 3. Fases de Ejecución TDD

1. **Fase RED / Refactor de Tests:**
   - Refactorizar [`ReporteServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ReporteServiceTest.java) incorporando estructura AAA, nomenclatura semántica y los 2 nuevos tests de borde (`RN-03` parametrizado y `RN-05`).
   - Crear `src/test/java/com/analista/mzsublimaciones/ReporteControllerTest.java` bajo patrón AAA.
2. **Fase GREEN:**
   - Ejecutar `./mvnw.cmd test "-Dtest=ReporteServiceTest,ReporteControllerTest"` y verificar que el 100% de las pruebas pasen sin errores.
3. **Fase REFACTOR & Cierre:**
   - Generar `docs/requirements/fin-02-reportes-financieros/walkthrough.md` con la evidencia de consola.
