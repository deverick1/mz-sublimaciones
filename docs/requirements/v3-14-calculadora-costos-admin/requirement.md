# Requerimiento de Negocio — Calculadora Interna de Costos Solo-Diseño (`v3-14`)

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo / Extensión** | `v3-14` *(Herramienta Interna ADMIN)* |
| **Module Slug** | `v3-14-calculadora-costos-admin` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) |
| **Esquema DB** | Flyway `V8__calculadora_costos_admin.sql` (`calculadora_costos_config` + `calculadora_dimension_precio`) |
| **Seguridad (`RNF01`)** | Acceso exclusivo `ADMIN` bajo `/api/admin/calculadora/**`; `EMPLEADO` y `CLIENTE` reciben `403 Forbidden`. |

---

## 2. Historia de Usuario

**HU-01 — Como Administrador del taller (`ADMIN`),**  
**necesito** contar con una calculadora interna en `/admin` enfocada exclusivamente en **diseño/estampa (sin remera)** tanto para **DTF** (por metro lineal y estampas que entran por metro) como para **Sublimación** (hoja A4 papel/tinta + servicio de bajada de plancha por cara y descuentos por cantidad),  
**para** simular el impacto de aumentos de insumos antes de aplicarlos a mi matriz solo-diseño y armar presupuestos rápidos multi-dimensión por WhatsApp o mostrador.

---

## 3. Criterios de Aceptación

### `CA-01` — Desacoplamiento Total de Remeras, Tienda Pública y `TarifaEstampado`
1. Es una herramienta **100% interna del panel `/admin`**: no crea calculadoras en la tienda pública ni altera `TarifaEstampado` (precios con remera en `/editor` y `/api/publico/tarifas`).
2. Todo cálculo contempla **únicamente costos y precios de diseño/estampa** (impresión + bajada de plancha en Sublimación; fracción de metro + merma en DTF).

### `CA-02` — Variables Editables y Seguridad Estándar (`ADMIN` Only)
1. `GET /api/admin/calculadora/configuracion`, `POST /api/admin/calculadora/simular`, `POST /api/admin/calculadora/aplicar` y `POST /api/admin/calculadora/presupuestar` requieren rol **`ADMIN`** (`403` para `EMPLEADO` y `CLIENTE`; rechazo `401` sin sesión).
2. La tabla semilla `V8` provee las `10` dimensiones preestablecidas (`5` DTF y `5` Sublimación) junto con variables iniciales configurables (`costoMetroDtf = 23000.00`, `costoHojaA4Sublimacion = 420.00`, `costoBajadaPlancha = 500.00`, márgenes `%`, merma DTF `%` y redondeo comercial).

### `CA-03` — Simulación sin Persistencia y Aplicación Transaccional (`BigDecimal` `HALF_UP` / `CEILING`)
1. `POST /api/admin/calculadora/simular` recalcula en `BigDecimal` costos nuevos, precios sugeridos por tramo y ganancias netas para las `10` dimensiones devolviendo vista previa comparativa **sin modificar la base de datos**.
2. `POST /api/admin/calculadora/aplicar` persiste la nueva configuración y actualiza los precios recalculados de todas las dimensiones solo-diseño.
3. Rechaza con `400 Bad Request` costos `<= 0`, merma `< 0` o `>= 90%`, márgenes `< 0` o tramos de Sublimación invertidos (`margenTramo1 < margenTramo2 || margenTramo2 < margenTramo3`).

### `CA-04` — Presupuestador Rápido Multi-Dimensión
1. `POST /api/admin/calculadora/presupuestar` recibe `{ tecnica, items: [{ dimensionId, cantidad }] }` y valida que todas las líneas pertenezcan a la técnica elegida y tengan `cantidad >= 1`.
2. Para **DTF**, calcula consumo total en metros ($\sum \frac{\text{cantidad}}{\text{entranPorMetro}}$), costo total (con merma), precio total, ganancia neta, seña 50% y texto `resumenWhatsapp`.
3. Para **Sublimación**, suma cantidades para resolver el tramo (`1–4`, `5–9`, `10+`), calcula hojas A4 totales, bajadas de plancha totales, costo total, precio total, ganancia neta y `resumenWhatsapp`.

### `CA-05` — UI en `/admin` (`#view-calculadora`)
1. La barra lateral muestra `"Calculadora de costos"` (`data-view="calculadora"`) exclusivamente para `ADMIN`.
2. Expone formulario de variables (`#calcConfigForm`), botones **`Simular vista previa`** (`#btnSimularCalc`) y **`Aplicar nuevos precios`** (`#btnAplicarCalc`), matriz comparativa responsive (`#calcMatrizBody`) y presupuestador multi-dimensión con **`Copiar presupuesto`** (`#btnCopiarPresupuesto`), validado sintácticamente con `node --check`.
