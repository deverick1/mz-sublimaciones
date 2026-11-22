# Plan de Implementación — Calculadora Interna de Costos Solo-Diseño (`v3-14`)

**Slug:** `v3-14-calculadora-costos-admin`  
**Metodología:** ATDD $\rightarrow$ TDD RED $\rightarrow$ TDD GREEN $\rightarrow$ TDD REFACTOR (`AGENTS.md` + `atdd-tdd-aaa-specialist` + `modern-web-guidance`)

---

## 1. Arquitectura y Fórmulas Financieras (`BigDecimal` `HALF_UP`)

```mermaid
flowchart LR
    U["ADMIN (/admin)"] -->|"1. Edita variables"| F["#calcConfigForm"]
    F -->|"POST /api/admin/calculadora/simular"| S["CalculadoraCostosAdminService<br>(sin persistir)"]
    S -->|"Delta Actual vs Nuevo + Ganancia"| M["Matriz 10 Dimensiones"]
    F -->|"POST /api/admin/calculadora/aplicar"| A["Flyway V8 MySQL<br>calculadora_costos_config<br>calculadora_dimension_precio"]
    U -->|"2. Arma presupuesto"| P["Presupuestador Multi-Dimensión"]
    P -->|"POST /api/admin/calculadora/presupuestar"| R["Consumo (m / A4 + bajadas)<br>Costo / Precio / Ganancia / WhatsApp"]
```

### Fórmulas Solo-Diseño
1. **DTF:**
   $$\text{costo}_{\text{dim}} = \text{scale}_2\left(\frac{\text{costoMetroDtf}}{\text{entranPorMetro} \times \left(1 - \frac{\text{mermaPct}}{100}\right)}\right)$$
   $$\text{precio}_{\text{dim}} = \text{roundUp}\left(\text{costo}_{\text{dim}} \times \left(1 + \frac{\text{margenDtfPct}}{100}\right), \; \text{redondeoDtf}\right)$$
   $$\text{metrosTotales} = \sum \frac{\text{cantidad}_i}{\text{entranPorMetro}_i}$$
2. **Sublimación (Impresión + Bajada de Plancha por Cara):**
   $$\text{costo}_{\text{dim}} = \text{scale}_2\left(\text{costoHojaA4} \times \text{factorHojaA4} + \text{costoBajadaPlancha} \times \text{bajadasPlancha}\right)$$
   $$\text{precio}_{\text{tramo } k} = \text{roundUp}\left(\text{costo}_{\text{dim}} \times \left(1 + \frac{\text{margenTramo}_k}{100}\right), \; \text{redondeoSublimacion}\right)$$
   - `roundUp(valor, paso)` redondea hacia arriba (`RoundingMode.CEILING`) al múltiplo `paso` cuando `paso > 1`.

---

## 2. Inventario de Archivos

| Capa | Archivo | Responsabilidad |
| :--- | :--- | :--- |
| DB Migration | `src/main/resources/db/migration/V8__calculadora_costos_admin.sql` | Tablas `calculadora_costos_config` y `calculadora_dimension_precio` + seed oficial 10 dimensiones solo-diseño. |
| Domain & Repo | `Model/CalculadoraCostosConfig.java`, `Model/CalculadoraDimensionPrecio.java`, `Repository/*Repository.java` | Mapeo JPA de variables y dimensiones. |
| DTOs | `Dto/Calculadora*.java` (9 records) | Request/Response tipados sin mezcla con `TarifaEstampado` ni remeras. |
| Service | `Service/CalculadoraCostosAdminService.java` | Validación, fórmulas `BigDecimal`, simulación sin flush, aplicación transaccional y presupuestador multi-dimensión. |
| Controller | `Controller/CalculadoraCostosAdminController.java` | Endpoints `/api/admin/calculadora/{configuracion,simular,aplicar,presupuestar}`. |
| UI Admin | `templates/admin/secciones/calculadora.html`, `barra-lateral.html`, `panel-gestion.html`, `static/js/calculadora-admin.js`, `dashboard.js`, `static/css/admin.css` | Sección `"Calculadora de costos"` exclusiva `ADMIN`, tabla `@container`, UMD JS validado en Node. |
| Tests | `src/test/java/com/analista/mzsublimaciones/CalculadoraCostosAdminTest.java` | Suite TDD AAA cubriendo `CA-01`..`CA-05`, RBAC, `400`, `BigDecimal`, Node.js y MockMvc. |
