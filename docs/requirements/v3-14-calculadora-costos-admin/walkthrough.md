# Walkthrough de Verificación — [V3-14] Presupuestador Rápido de Taller Solo-Diseño (ADMIN)

**Módulo:** `v3-14-calculadora-costos-admin`  
**Estado:** ✅ **Completado y Verificado en Verde**  
**Fecha:** `2026-11-21`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md)

---

## 1. Resumen de Implementación

### Base de Datos y Dominio (`V8`, Modelos, Repositorios y DTOs)
- [**`V8__calculadora_costos_admin.sql`**](../../../src/main/resources/db/migration/V8__calculadora_costos_admin.sql): crea las tablas `calculadora_costos_config` (parámetros globales de costo, márgenes por tramo y redondeo comercial; fila inicial `id = 1`) y `calculadora_dimension_precio` (10 dimensiones semilla exclusivas para **solo diseño / estampa**: 5 de `SUBLIMACION` con `factor_hoja_a4` y `bajadas_plancha`, y 5 de `DTF` con fracción equivalente por metro `consumo_metro`), totalmente desacopladas de `tarifas_estampado`.
- **Modelos y Repositorios:** [`CalculadoraCostosConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/CalculadoraCostosConfig.java), [`CalculadoraDimensionPrecio.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/CalculadoraDimensionPrecio.java), [`CalculadoraCostosConfigRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/CalculadoraCostosConfigRepository.java), [`CalculadoraDimensionPrecioRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/CalculadoraDimensionPrecioRepository.java).
- **DTOs:** `CalculadoraConfigDto`, `CalculadoraConfigRequest`, `CalculadoraDimensionDto`, `CalculadoraEstadoResponse`, `CalculadoraSimulacionItemDto`, `CalculadoraSimulacionResponse`, `CalculadoraPresupuestoRequest`, `CalculadoraPresupuestoLineaDto` y `CalculadoraPresupuestoResponse` en `src/main/java/com/analista/mzsublimaciones/Dto/`.

### Lógica de Cálculo y API REST Interna (`/api/admin/calculadora`)
- [**`CalculadoraCostosAdminService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/CalculadoraCostosAdminService.java): calcula consumo de insumos (metros de DTF o hojas A4 + bajadas de plancha), costo real, margen y precio sugerido solo-diseño (sin prendas) aplicando redondeo comercial y tramos mayoristas de Sublimación (`1–4`, `5–9`, `10+`).
- [**`CalculadoraCostosAdminController.java`**](../../../src/main/java/com/analista/mzsublimaciones/Controller/CalculadoraCostosAdminController.java): endpoints `/api/admin/calculadora/configuracion`, `/simular`, `/aplicar` y `/presupuestar` protegidos bajo `/api/admin/**` (`401` anónimo, `403` `EMPLEADO` y `CLIENTE`, `200` solo `ADMIN`).

### Interfaz `ADMIN` Simplificada en `/admin`
- [**`calculadora.html`**](../../../src/main/resources/templates/admin/secciones/calculadora.html): simplificada para dejar únicamente la tarjeta **"Presupuestador rápido de taller"** (`.calc-pres-card`), eliminando el formulario **"Variables de costos solo diseño"** y la matriz comparativa. Reubica `#calcError` (`role="alert"`) y `#calcFeedback` (`role="status" aria-live="polite"`) dentro de la tarjeta activa.
- [**`calculadora-admin.js`**](../../../src/main/resources/static/js/calculadora-admin.js): módulo UMD que exporta `validarLineaPresupuesto({ dimensionId, cantidad })` (validando entero `>= 1` y `<= 10000` con `aria-invalid="true"` + foco al fallar), carga las dimensiones desde `GET /api/admin/calculadora/configuracion`, cotiza múltiples medidas con `POST /api/admin/calculadora/presupuestar` y copia el resumen listo para WhatsApp.
- [**`barra-lateral.html`**](../../../src/main/resources/templates/admin/componentesAdmin/barra-lateral.html), [**`panel-gestion.html`**](../../../src/main/resources/templates/admin/panelGestion/panel-gestion.html), [**`dashboard.js`**](../../../src/main/resources/static/js/dashboard.js) y [**`admin.css`**](../../../src/main/resources/static/css/admin.css): vista exclusiva para `PERMISOS_POR_ROL.ADMIN` con grilla de 4 KPIs (`.calc-kpi-grid`) y tabla responsive dentro de `.table-wrapper` (`tabindex="0"` y `@container (width < 480px)`).

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de la suite Maven (`.\mvnw.cmd test`) tras simplificar la vista a solo **Presupuestador rápido de taller**:

```text
Tests run: 513, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 28.055 s)
```

| Suite / Verificación | Resultado | Evidencia clave observada |
| :--- | :---: | :--- |
| Flyway `V8__calculadora_costos_admin.sql` | ✅ | Esquema `mz_2026` validado en versión `v8` (`Successfully validated 9 migrations`). |
| [`CalculadoraCostosAdminTest`](../../../src/test/java/com/analista/mzsublimaciones/CalculadoraCostosAdminTest.java) | `5/5` ✅ (`0` fallos, `0` errores) | Fase RED previa (`1` fallo por presencia de `#calcConfigForm`) -> Fase GREEN (`5/5`): bloqueo de roles (`401`/`403`), API de configuración/simulación/presupuestador, verificación HTML en `/admin` asegurando solo **Presupuestador rápido de taller** (sin `#calcConfigForm` ni `#calcMatrizBody`) y evaluación Node de `validarLineaPresupuesto`. |
| [`ViewRenderingTest`](../../../src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) | `35/35` ✅ (`0` fallos, `0` errores) | Renderizado Thymeleaf completo incluyendo `/admin` y validación sintáctica `node --check` sobre los JS. |
| [`SecurityAccessTest`](../../../src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java) y resto de la suite | `473/473` ✅ | Cobertura de seguridad (`81` casos en `SecurityAccessTest`) y módulos previos (`513/513` totales en verde). |

### Verificación con Servidor Activo (`http://localhost:8080`)
- `GET http://localhost:8080/api/publico/health` -> `{"service":"mz-sublimaciones","version":"3.1","status":"UP"}`.
- `GET http://localhost:8080/admin` -> contiene `Presupuestador rápido de taller`, sin `calcConfigForm` ni `calcMatrizBody`.
- `GET http://localhost:8080/js/calculadora-admin.js` -> sirve el script actualizado con `validarLineaPresupuesto`.

---

## 3. Criterios de Aprobación

| Criterio | Estado | Descripción |
| :--- | :---: | :--- |
| Solo "Presupuestador rápido de taller" en UI | ✅ | Eliminado el panel **"Variables de costos solo diseño"** y la matriz; queda únicamente el presupuestador multi-medida. |
| Exclusivo `ADMIN` y solo estampa (sin prendas) | ✅ | Visible solo en `PERMISOS_POR_ROL.ADMIN`; backend protegido (`401`/`403`) y sin alterar `tarifas_estampado`. |
| Validación cliente y resumen WhatsApp | ✅ | `validarLineaPresupuesto` protege cantidades (`1–10.000`) con `aria-invalid` y foco accesible; copia resumen WhatsApp y muestra costo, precio, seña 50% y ganancia neta. |
