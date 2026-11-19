# SYSTEM_SPEC: MZ_SUBLIMACIONES (v3.1 - Producción & ATDD/TDD Ready)

> **Documentos Relacionados:**
> * Gobernanza e Ingeniería: [`AGENTS.md`](../AGENTS.md)
> * Decisiones de Arquitectura (ADR): [`docs/adr/ADR-001-arquitectura-mvp-v3.md`](adr/ADR-001-arquitectura-mvp-v3.md)
> * Propuestas UX/UI y Flujos de Negocio: [`docs/PROPUESTAS-UX-UI-Y-FLUJO-NEGOCIO-V3.md`](PROPUESTAS-UX-UI-Y-FLUJO-NEGOCIO-V3.md)
> * Registro Vivo de Implementación Modular: [`docs/ROADMAP-MODULOS-MVP-V3.md`](ROADMAP-MODULOS-MVP-V3.md)

---

## 1. METADATA & TECH_STACK

* **Dominio:** E-commerce + Gestión de Taller (Sublimación Textil/Tazas, Estampado DTF y Venta de Packs Digitales).
* **Arquitectura:** Monolito Web MVC Responsive (sin app móvil nativa), con API REST interna (`/api/**`) limpia para futuras integraciones.
* **Backend:** Java 17+, Spring Boot 3.5+, Spring Web, Spring Security, Spring Data JPA (Hibernate), Lombok, **Flyway** (migraciones SQL versionadas).
* **Frontend (Decisión Cerrada MVP — ver `ADR-001.1`):** **Thymeleaf, HTML5, CSS3, Bootstrap 5 y Vanilla JS modular**. Se descarta reescribir a Angular para el MVP con el fin de aprovechar las vistas, estilos, módulos JS y suites de pruebas existentes, priorizando estabilidad y salida rápida a producción.
* **DB & Integraciones:**
  * **Base de Datos:** MySQL 8+ (esquema gestionado por Flyway; `ddl-auto=validate` en producción).
  * **Object Storage:** AWS SDK v2 S3 (`ObjectStorageService` intercambiable entre `LocalObjectStorageService` en `dev`/`test` y `S3ObjectStorageService` en `prod` compatible con AWS S3, Cloudflare R2, DigitalOcean Spaces y MinIO).
  * **Pagos:** API Mercado Pago (**Checkout Pro** vía `/checkout/preferences` + Webhooks con validación HMAC-SHA256 e idempotencia).
  * **Notificaciones:** `spring-boot-starter-mail` (`JavaMailSender`) con ejecución asíncrona (`@Async`) y persistencia de estado (`NotificacionEmail`).

---

## 2. ROLES & RBAC (Spring Security)

El sistema opera con **3 roles oficiales** en `Rol` (`ADMIN`, `EMPLEADO`, `CLIENTE`), descartando roles intermedios innecesarios en esta etapa del negocio:

* **`ADMIN`:** Acceso total al sistema (CRUD catálogo, tarifas de estampado, packs digitales `.rar`/`.zip`/`.pdf`, insumos/stock, usuarios internos, dashboard financiero, reportes y ganancias, caja, pedidos y taller).
* **`EMPLEADO`:** Operación integral de taller y mostrador/caja: consultar cola de pedidos, descargar archivos gráficos de clientes, avanzar estados de producción (`CONFIRMADO` $\rightarrow$ `EN_PRODUCCION` $\rightarrow$ `TERMINADO` $\rightarrow$ `ENTREGADO` sujeto al bloqueo por saldo pendiente), cargar pedidos presenciales (`RF08`), registrar cobros de señas/saldos en caja (`RF10`), buscar/dar de alta clientes (`RF01`) y registrar baja manual de consumibles (`RF11`). **Sin acceso** a reportes financieros, costos/ganancias, CRUD de tarifas/catálogo ni gestión de usuarios.
* **`CLIENTE`:** Registro/Login, navegación por catálogo, carrito dinámico, checkout Mercado Pago, subida de archivos de personalización (`JPG`/`PNG`/`PDF`), seguimiento en `"Mis Pedidos"`, pago de saldo restante online y descarga segura anti-IDOR de packs digitales comprados (`RF07`).

### 2.1. Matriz de Permisos por Módulo / Endpoint

| Módulo / Recurso | `ADMIN` | `EMPLEADO` | `CLIENTE` | Público (Anónimo) |
| :--- | :---: | :---: | :---: | :---: |
| Catálogo público y cálculo de carrito (`/`, `/catalogo*`, `/api/publico/productos/**`, `/api/publico/tarifas/**`) | ✅ | ✅ | ✅ | ✅ |
| Registro / Login (`/api/auth/**`) | ✅ | ✅ | ✅ | ✅ |
| Subida temporal de diseños de cliente (`/api/publico/disenos/**`) | ✅ | ✅ | ✅ | ✅ |
| Checkout Web y creación de preferencia MP (`/api/publico/checkout/**`) | ✅ | ❌ | ✅ | ❌ *(requiere cuenta cliente vinculada para trazabilidad anti-IDOR)* |
| Webhook Mercado Pago (`/api/publico/mercadopago/webhook`) | N/A | N/A | N/A | ✅ *(validado por firma HMAC-SHA256)* |
| Portal "Mis Pedidos", Pago de Saldo MP y Descarga segura de Packs (`/api/cliente/**`, `/cliente/packs/descargar/{detalleId}`) | ✅ | ❌ | ✅ *(solo propios)* | ❌ |
| Pedidos de Taller — Ver, descargar diseños, cambiar estado (`/api/pedidos/**`) | ✅ | ✅ | ❌ | ❌ |
| Pedidos Presenciales — Mostrador (`POST /api/pedidos/presencial`) | ✅ | ✅ | ❌ | ❌ |
| Caja y Cobros Manuales (`/api/pagos/**`) | ✅ | ✅ | ❌ | ❌ |
| Clientes — Listado, alta rápida e historial (`/api/clientes/**`) | ✅ | ✅ | ❌ | ❌ |
| Insumos — Baja manual de consumibles (`POST /api/insumos/{id}/consumo`) | ✅ | ✅ | ❌ | ❌ |
| Insumos, Productos, Tarifas, Packs Digitales CRUD (`/api/insumos/**`, `/api/admin/**`) | ✅ | ❌ | ❌ | ❌ |
| Reportes Financieros, Costos y Ganancias (`/api/reportes/**`) | ✅ | ❌ | ❌ | ❌ |

### 2.2. Estrategia de Autenticación (JWT + Cookie HttpOnly)
* La autenticación emite un JWT firmado (HS256 con secreto externalizado por variable de entorno) entregado tanto en respuesta JSON (`Authorization: Bearer`) para llamadas API como en **Cookie `HttpOnly; SameSite=Lax; Path=/`** (`Secure` activo en perfil `prod`).
* Esta estrategia dual permite que descargas directas del navegador (ej. `<a href="/cliente/packs/descargar/{detalleId}">` de archivos `.rar` pesados) envíen credenciales de forma automática y segura sin exponer el JWT en `query params` ni en `localStorage` vulnerable a XSS.

---

## 3. REGLAS DE NEGOCIO (CORE LOGIC)

### 3.1. Líneas de Producto y Técnicas
1. **Textil Sublimación (`TEXTIL_SUBLIMACION`):** Prendas de poliéster/modal/spum blancas o claras (`InsumoBase`). Admite venta lisa o personalizada por tamaño de estampa (`TarifaEstampado`).
2. **Textil DTF (`TEXTIL_DTF`):** Prendas de algodón/colores variados (`InsumoBase`). Personalizado por tamaño de estampa fraccionado por metro de rollo (`TarifaEstampado`).
3. **Rígidos - Tazas (`TAZA`):** Tazas sublimables (`InsumoBase`). Precios administrables por `ADMIN` vía CRUD.
4. **Productos Digitales (`DIGITAL_PACK`):** Packs de diseños listos para imprimir comprimidos en `.rar` (o `.zip`/`.pdf`).
   * **Gestión Admin:** CRUD dedicado donde `ADMIN` sube el archivo `.rar`/`.zip`/`.pdf` (almacenado en prefijo **privado** de Object Storage), imagen de portada (prefijo **público**), descripción y define el `precio_fijo` libremente.
   * **Reglas Comerciales:** NO consume stock físico, NO pasa por taller, **admite elegir pago de seña del $50\%$ o total del $100\%$ (igual que los productos físicos)**; la descarga mediante endpoint protegido se habilita únicamente cuando el pedido está saldado al $100\%$ (`saldo_pendiente == 0.00`, estado `PAGADO_DISPONIBLE`).

### 3.2. Personalización en UI
* Para ítems personalizados (`FISICO_PERSONALIZADO`), el cliente selecciona técnica (`SUBLIMACION` o `DTF`), variante/tamaño de estampa (`TarifaEstampado`), talle/color (`InsumoBase`), adjunta archivo gráfico (`JPG`/`PNG`/`PDF`) —o **dos archivos (`FRENTE` y `ESPALDA`)** cuando la estampa elegida es `Frente + espalda`— y completa `notas_diseno`.
* **Flujo Taller:** NO requiere aprobación previa de muestra/mockup; acreditada la seña (o el total), pasa directo a cola de producción (`CONFIRMADO`).

### 3.3. Motor de Precios, Escalas del Carrito y Precisión Contable
> **Regla de Precisión Contable (Obligatoria):** Todo importe, tarifa, costo, subtotal, pago, seña y ganancia en el backend Java debe calcularse y persistirse con **`BigDecimal`** (redondeo `RoundingMode.HALF_UP` a 2 decimales) y columnas MySQL **`DECIMAL(12,2)`**. Queda prohibido el uso de `double`/`float` para cálculos monetarios.

1. **Regla de Acumulación Textil Sublimación:**
   * Sea $Q_{\text{sub}}$ la suma total de unidades de todos los ítems de `TEXTIL_SUBLIMACION` en el carrito (sin importar si mezclan distintos tamaños de estampa, colores o talles).
   * **Importante:** Las `TAZA`, los ítems `TEXTIL_DTF` y los `DIGITAL_PACK` **NO** suman para $Q_{\text{sub}}$.
   * Escalas aplicadas a cada ítem `TEXTIL_SUBLIMACION`:
     * Tramo 1 (Minorista): si $1 \le Q_{\text{sub}} \le 4 \rightarrow$ aplica `precio_tramo_1`.
     * Tramo 2 (Semi-mayorista): si $5 \le Q_{\text{sub}} \le 9 \rightarrow$ aplica `precio_tramo_2`.
     * Tramo 3 (Mayorista): si $Q_{\text{sub}} \ge 10 \rightarrow$ aplica `precio_tramo_3`.
2. **Regla Textil DTF:**
   * Precio unitario fijo según tamaño de estampa (`precio_tramo_1`), sin escalas por volumen. Incluye tarifa especial `Pedido mínimo (1 remera = 1m)` para impresiones unitarias de metro completo.
   * **Convención Contable DTF Oficial:**
     * $\text{Costo Total Insumo} = \text{Remera Base } (\$12.000) + \text{Costo DTF}$
     * $\text{Precio Final} = \text{Remera Base } (\$12.000) + \text{Plancha } (\$2.500) + (\text{Costo DTF} \times 1.5)$
     * $\text{Ganancia Neta} = \text{Precio Final} - \text{Costo Total Insumo} = \text{Plancha } (\$2.500) + 0.5 \times \text{Costo DTF}$ (el costo de plancha forma parte del margen operativo/mano de obra).
3. **Tazas y Lisos:** Precio y costo configurados en la entidad `Producto` / `InsumoBase` (editable por `ADMIN`).
4. **Packs Digitales:** `precio_fijo` unitario definido por `ADMIN` (`costo_fijo = 0.00` salvo configuración específica).
5. **Trazabilidad de Ganancia:** Cada línea de pedido (`DetallePedido`) guarda un snapshot inmutable de `precio_unitario_aplicado` y `costo_unitario_aplicado` al momento de la compra para calcular ganancia neta exacta (`total - costo_total`) en reportes, inmune a futuros cambios de tarifas.

### 3.4. Tablas Oficiales de Tarifas y Costos (Seed Data)

#### A. Matriz Textil Sublimación (Bajada de plancha: $\$2.500$ por cara / $\$5.000$ frente+espalda)
| Estampa | Medida (cm) | Costo Insumo | Precio 1-4 u. | Ganancia (1-4) | Precio 5-9 u. | Ganancia (5-9) | Precio 10+ u. | Ganancia (10+) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Logo bolsillo | $8 \times 8$ | $\$8.542$ | $\$11.000$ | $\$2.458$ | $\$9.500$ | $\$958$ | $\$9.000$ | $\$458$ |
| Logo chico | $10 \times 10$ | $\$8.567$ | $\$11.000$ | $\$2.433$ | $\$9.500$ | $\$933$ | $\$9.000$ | $\$433$ |
| Media hoja | $21 \times 14.8$ | $\$8.710$ | $\$11.200$ | $\$2.490$ | $\$9.700$ | $\$990$ | $\$9.200$ | $\$490$ |
| Hoja A4 completa | $21 \times 29.7$ | $\$8.920$ | $\$11.500$ | $\$2.580$ | $\$10.000$ | $\$1.080$ | $\$9.500$ | $\$580$ |
| Frente + espalda | $2 \text{ hojas A4}$ | $\$11.840$ | $\$15.000$ | $\$3.160$ | $\$13.500$ | $\$1.660$ | $\$12.800$ | $\$960$ |

#### B. Matriz Textil DTF (Remera base: $\$12.000$ | Plancha: $\$2.500$ | Rollo 1m: $\$23.000$)
| Estampa | Entran/m | Costo DTF | Costo Total Insumo | Precio Final | Ganancia Neta |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Logo chico ($10 \times 10$) | $12$ | $\$1.917$ | $\$13.917$ | $\$17.375$ | $\$3.458$ |
| Pecho / A4 ($21 \times 30$) | $6$ | $\$3.833$ | $\$15.833$ | $\$20.250$ | $\$4.417$ |
| Grande ($28 \times 35$) | $4$ | $\$5.750$ | $\$17.750$ | $\$23.125$ | $\$5.375$ |
| Espalda ($40 \times 50$) | $2$ | $\$11.500$ | $\$23.500$ | $\$31.750$ | $\$8.250$ |
| Pedido mínimo (1 remera = 1m) | $1$ | $\$23.000$ | $\$35.000$ | $\$49.000$ | $\$14.000$ |

### 3.5. Pagos, Stock y Máquina de Estados
* **Pagos Web (Exclusivamente Mercado Pago Checkout Pro):**
  * **Elección Universal Sin Restricción por Modalidad:** Tanto en carritos **físicos**, **digitales puros (`DIGITAL_PACK`)** como **mixtos**, el cliente siempre puede elegir pagar la **Seña del $50\%$** (`SENA_50`) o el **Total $100\%$** (`TOTAL_100`).
  * **Regla Unificada de Entrega y Descarga (`saldo_pendiente == 0.00`):** Ningún pedido físico puede pasar a `ENTREGADO` ni ningún `DIGITAL_PACK` habilita su descarga (`descarga_habilitada = true`) mientras `saldo_pendiente > 0.00`. Si el cliente abonó inicialmente la seña del $50\%$, podrá completar el `SALDO_RESTANTE` (50%) luego mediante **Mercado Pago** desde `"Mis Pedidos"` o de forma **presencial** en caja (`ADMIN`/`EMPLEADO`), momento en el cual se desbloquean la entrega física y/o la descarga digital.
* **Pagos Local (`PRESENCIAL`):** Cargados por `ADMIN` o `EMPLEADO` en **`EFECTIVO`** o **`MERCADO_PAGO`**. Admite seña $\ge 50\%$ o $100\%$ total en cualquier modalidad y cobro posterior de `SALDO_RESTANTE`.
* **Descuento de Stock (`InsumoBase`):** Se ejecuta **exclusivamente al acreditarse el pago inicial** ($\ge 50\%$ seña o $100\%$ total) vía Webhook MP idempotente o registro presencial en Caja. Nunca se descuenta stock al crear un carrito o preferencia impaga.
* **Política Sin Stock ("A Producir"):** Si `stock_actual < cantidad`, NO bloquea la compra; descuenta inventario permitiendo saldo negativo, marca `Pedido.requiere_reposicion = true`, registra `MovimientoStock` y emite alerta al `ADMIN`.
* **Consumibles (Tintas/Papel/Rollo DTF):** Baja manual por unidad cerrada (resma/botella/rollo) mediante `EMPLEADO` o `ADMIN`, registrando `MovimientoStock` y alertando cuando `stock_actual <= stock_minimo`.
* **Máquina de Estados Pedido Digital Puro:**
  * `PENDIENTE_PAGO` $\rightarrow$ `SENADO` (si abonó seña $50\%$; descarga bloqueada hasta saldar) $\rightarrow$ `PAGADO_DISPONIBLE` (al completar $100\%$, `saldo_pendiente == 0.00`: habilita descargas + email confirmación).
  * `PENDIENTE_PAGO` $\rightarrow$ `PAGADO_DISPONIBLE` (si abonó $100\%$ directo) | `CANCELADO`.
* **Máquina de Estados Pedido Físico / Mixto:**
  * `PENDIENTE_SENA` $\rightarrow$ `CONFIRMADO` (al acreditar $\ge 50\%$: descuenta `InsumoBase` + email `@Async`; si incluye digitales y pagó $100\%$, habilita descargas inmediatamente; si pagó $50\%$, habilita descargas cuando `saldo_pendiente == 0.00`) $\rightarrow$ `EN_PRODUCCION` $\rightarrow$ `TERMINADO` (email automático `@Async`) $\rightarrow$ `ENTREGADO` (**bloqueado estrictamente si `saldo_pendiente > 0`**).
  * `CANCELADO`: permitido desde `PENDIENTE_SENA` / `PENDIENTE_PAGO` (sin reposición) o desde `CONFIRMADO` / `EN_PRODUCCION` (restituye `InsumoBase` registrando `MovimientoStock(CANCELACION)`). Prohibido cancelar pedidos `TERMINADO` o `ENTREGADO`.

### 3.6. Arquitectura de Object Storage (AWS S3 / Compatible S3 / Local)
* Todo archivo binario (portadas de catálogo, archivos gráficos de clientes y packs `.rar`/`.zip`/`.pdf`) se gestiona mediante la interfaz **`ObjectStorageService`**, prohibiéndose guardar payloads Base64 en columnas `@Lob LONGTEXT` de MySQL.
* **Implementaciones intercambiables por perfil (`app.storage.provider=local|s3`):**
  * `LocalObjectStorageService` (`dev`/`test`): almacenamiento en disco local (`./data/storage/`).
  * `S3ObjectStorageService` (`prod`): AWS SDK v2 (`software.amazon.awssdk:s3`) con `endpoint`, `region`, `bucket`, `accessKey` y `secretKey` configurables vía variables de entorno (compatible con **AWS S3, Cloudflare R2, DigitalOcean Spaces y MinIO**).
* **Segregación Público vs. Privado:**
  * **Prefijo Público (`public/productos/`, `public/portadas/`):** fotos públicas del catálogo.
  * **Prefijo Privado (`private/disenos-clientes/`, `private/packs-digitales/`):** archivos confidenciales de clientes y packs digitales vendibles. **Nunca se sirven de forma pública directa.** Su descarga se realiza mediante **streaming (`InputStream` / `StreamingResponseBody`)** en endpoints autenticados que validan rol y propiedad del pedido (anti-IDOR), o mediante Presigned URLs efímeras cuando el proveedor S3 esté activo.

---

## 4. MODELO DE DATOS LÓGICO (JPA ENTITIES & FLYWAY)

* **`Usuario`**: `id (BIGINT)`, `nombre`, `email (UK)`, `password (BCrypt)`, `telefono`, `rol (ENUM: ADMIN|EMPLEADO|CLIENTE)`, `activo`.
* **`Cliente`**: `id (BIGINT)`, `usuario_id (FK nullable UK -> usuarios)`, `nombre`, `apellido`, `email`, `telefono`, `direccion`, `fecha_alta`. *(Permite asociar cuentas web con `Usuario` para validación anti-IDOR y registrar clientes mostrador sin login).*
* **`InsumoBase`**: `id (BIGINT)`, `nombre`, `categoria (ENUM: TEXTIL_SUBLIMACION|TEXTIL_DTF|TAZA|CONSUMIBLE)`, `talle`, `color`, `stock_actual (INT, permite negativos)`, `stock_minimo (INT)`, `costo_unitario (DECIMAL(12,2))`, `es_consumible (BOOLEAN)`, `activo`.
* **`MovimientoStock`**: `id (BIGINT)`, `insumo_base_id (FK)`, `tipo (ENUM: VENTA|CANCELACION|REPOSICION|BAJA_CONSUMIBLE|AJUSTE)`, `cantidad_delta (INT)`, `stock_resultante (INT)`, `pedido_id (FK nullable)`, `motivo`, `usuario_id (FK nullable)`, `fecha`.
* **`TarifaEstampado`**: `id (BIGINT)`, `tecnica (ENUM: SUBLIMACION|DTF)`, `nombre_estampa`, `medida_cm`, `entran_por_metro (INT nullable)`, `costo_insumo_total (DECIMAL(12,2))`, `precio_tramo_1 (DECIMAL(12,2))`, `precio_tramo_2 (DECIMAL(12,2) nullable)`, `precio_tramo_3 (DECIMAL(12,2) nullable)`, `activo`.
* **`Producto`**: `id (BIGINT)`, `nombre`, `descripcion`, `tipo (ENUM: FISICO_LISO|FISICO_PERSONALIZADO|DIGITAL_PACK)`, `categoria (ENUM: TEXTIL|TAZA|DIGITAL)`, `tecnica_default (ENUM: SUBLIMACION|DTF|NONE)`, `precio_fijo (DECIMAL(12,2) nullable)`, `costo_fijo (DECIMAL(12,2) nullable)`, `archivo_digital_key (VARCHAR nullable)`, `imagen_portada_url (VARCHAR nullable)`, `insumo_base_id (FK nullable)`, `activo`.
* **`Pedido`**: `id (BIGINT)`, `codigo (UK)`, `cliente_id (FK)`, `canal (ENUM: WEB|PRESENCIAL)`, `estado (ENUM: PENDIENTE_PAGO|SENADO|PAGADO_DISPONIBLE|PENDIENTE_SENA|CONFIRMADO|EN_PRODUCCION|TERMINADO|ENTREGADO|CANCELADO)`, `forma_entrega (RETIRO|ENVIO|DIGITAL)`, `direccion_entrega`, `notas`, `fecha_creacion`, `fecha_entrega_est`, `total (DECIMAL(12,2))`, `costo_total (DECIMAL(12,2))`, `ganancia_estimada (DECIMAL(12,2))`, `monto_pagado (DECIMAL(12,2))`, `saldo_pendiente (DECIMAL(12,2))`, `requiere_reposicion (BOOLEAN)`, `mp_preference_id (VARCHAR nullable)`.
* **`DetallePedido`**: `id (BIGINT)`, `pedido_id (FK)`, `producto_id (FK)`, `tarifa_estampado_id (FK nullable)`, `insumo_base_id (FK nullable)`, `tecnica_aplicada (ENUM nullable)`, `talle (VARCHAR nullable)`, `color (VARCHAR nullable)`, `cantidad (INT)`, `precio_unitario_aplicado (DECIMAL(12,2))`, `costo_unitario_aplicado (DECIMAL(12,2))`, `subtotal (DECIMAL(12,2))`, `descarga_habilitada (BOOLEAN)`, `notas_diseno (TEXT)`.
* **`DetallePedidoArchivo`**: `id (BIGINT)`, `detalle_pedido_id (FK)`, `cara (ENUM: UNICA|FRENTE|ESPALDA)`, `storage_key (VARCHAR UK)`, `nombre_original`, `content_type`, `tamano_bytes (BIGINT)`.
* **`Pago`**: `id (BIGINT)`, `pedido_id (FK)`, `fecha (DATETIME)`, `monto (DECIMAL(12,2))`, `metodo (ENUM: MERCADO_PAGO|EFECTIVO)`, `tipo (ENUM: SENA_50|TOTAL_100|SALDO_RESTANTE)`, `mp_payment_id (VARCHAR UK nullable)`, `registrado_por_id (FK nullable -> usuarios)`.
* **`NotificacionEmail`**: `id (BIGINT)`, `pedido_id (FK)`, `destinatario`, `tipo (ENUM: PAGO_CONFIRMADO|PEDIDO_TERMINADO)`, `estado (ENUM: PENDIENTE|ENVIADO|ERROR)`, `intentos (INT)`, `ultimo_error (TEXT nullable)`, `fecha_creacion`, `fecha_envio (nullable)`.

---

## 5. REQUERIMIENTOS & ENDPOINTS CLAVE

### 5.1. Requerimientos Funcionales (RF)
| ID | Módulo | Especificación |
| :--- | :--- | :--- |
| **RF01** | Auth/Clientes | Registro/login de clientes (vinculando `Usuario` y `Cliente`); búsqueda e historial de compras para `ADMIN` y `EMPLEADO`. |
| **RF02** | Catálogo | Tienda filtrable por categoría (`TEXTIL`, `TAZA`, `DIGITAL`) y tipo (`FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK`). |
| **RF03** | Personalización | Selección de técnica (`SUBLIMACION`/`DTF`), tamaño de estampa (`TarifaEstampado`), talle/color (`InsumoBase`), subida a Object Storage (`JPG`/`PNG`/`PDF`, con soporte `FRENTE` + `ESPALDA`) y `notas_diseno`. |
| **RF04** | Carrito Dinámico | Cálculo en `BigDecimal` de tramos ($1\text{-}4$, $5\text{-}9$, $\ge 10$) sumando únicamente unidades de `TEXTIL_SUBLIMACION` mezcladas; aplicación de tarifas DTF, Tazas/Lisos y Packs. |
| **RF05** | Checkout MP | API Mercado Pago Checkout Pro con elección libre de $50\%$ seña o $100\%$ total para físicos, digitales (`DIGITAL_PACK`) y mixtos, más pago online del `SALDO_RESTANTE`. |
| **RF06** | CRUD Packs Digitales | Módulo exclusivo `ADMIN` para alta, edición, baja lógica y carga por streaming de archivos `.rar`/`.zip`/`.pdf` a Object Storage privado + portada pública con precio libre. |
| **RF07** | Descarga Segura | Endpoint dedicado (`GET /cliente/packs/descargar/{detalleId}`) que valida sesión del comprador (`Usuario.id == Pedido.cliente.usuario.id`) y `DetallePedido.descarga_habilitada == true` (`saldo_pendiente == 0.00`) antes de transferir el archivo por streaming. |
| **RF08** | Pedidos Local | Carga rápida de pedidos presenciales (`EFECTIVO`/`MERCADO_PAGO`) por `ADMIN`/`EMPLEADO` reutilizando el motor oficial de precios. |
| **RF09** | Gestión Taller | Filtrado de pedidos, detalle integral, descarga de archivos de cliente desde Object Storage y avance de estados (`CONFIRMADO` $\rightarrow$ `EN_PRODUCCION` $\rightarrow$ `TERMINADO` $\rightarrow$ `ENTREGADO`). |
| **RF10** | Caja/Saldos | Registro de cobros de saldo pendiente (`ADMIN`/`EMPLEADO`) con bloqueo pesimista (`PESSIMISTIC_WRITE`); bloqueo estricto de `ENTREGADO` y descarga digital si `saldo_pendiente > 0`. |
| **RF11** | Stock/Insumos | Descuento automático de `InsumoBase` al confirmar pago, soporte `"A Producir"` sin bloqueo (con `requiere_reposicion = true`), baja de consumibles, trazabilidad en `MovimientoStock` y alertas por `stock_minimo`. |
| **RF12** | Notificaciones/Reportes | Emails automáticos `@Async` (`JavaMailSender`) al confirmar pago y al pasar a `TERMINADO`; dashboard `ADMIN` con ventas, costos, ganancia neta (`total - costo_total`) y alertas. |

### 5.2. Requerimientos No Funcionales (RNF)
* **RNF01 (Seguridad):** RBAC de 3 roles (`ADMIN`, `EMPLEADO`, `CLIENTE`) con Spring Security, BCrypt, JWT + Cookie `HttpOnly`, ocultamiento de costos/ganancias al `EMPLEADO`, validación estricta anti-IDOR en descargas de archivos y cero secretos hardcodeados en el repositorio.
* **RNF02 (Responsive):** UI adaptable con Bootstrap 5 en tienda pública y panel de gestión.
* **RNF03 (Idempotencia & Concurrencia):** Firma HMAC-SHA256 en Webhooks MP, validación de `mp_payment_id` único a nivel BD (`UNIQUE`) e idempotencia transaccional con `PESSIMISTIC_WRITE` para evitar doble descuento de stock o sobrepagos.
* **RNF04 (Integridad Contable & Storage):** Aritmética `BigDecimal` en todo el dominio financiero y streaming en `ObjectStorageService` sin Base64 en MySQL.

---

## 6. CASOS DE USO FORMALES (RESUMEN EJECUTIVO)
* **CU01 — Realizar Pedido Online (`CLIENTE`):** Configura productos (Liso, Personalizado con técnica/estampa/archivos, o Pack Digital) $\rightarrow$ Carrito calcula tramos Sublimación ($Q_{\text{sub}}$) y tarifas DTF/Tazas/Digital $\rightarrow$ Checkout Pro MP (elección libre $50\%$ seña o $100\%$ total en cualquier modalidad) $\rightarrow$ Webhook acredita pago (idempotente por `mp_payment_id`), cambia estado (`CONFIRMADO` / `SENADO` / `PAGADO_DISPONIBLE`), habilita descargas digitales solo si `saldo_pendiente == 0`, descuenta `InsumoBase` (marca `requiere_reposicion` si stock $< 0$) y dispara email `@Async`.
* **CU02 — Gestionar CRUD de Packs Digitales (`ADMIN`):** `ADMIN` crea/edita producto `DIGITAL_PACK`, adjunta archivo comprimido `.rar`/`.zip`/`.pdf` (prefijo privado S3/Local vía streaming) y portada (prefijo público), fija precio libre y publica en catálogo.
* **CU03 — Descargar Pack Digital Comprado (`CLIENTE`):** Accede a `"Mis Pedidos"` $\rightarrow$ Si está en estado `SENADO` ($50\%$), abona el `SALDO_RESTANTE` vía Mercado Pago $\rightarrow$ Con `PAGADO_DISPONIBLE` (`saldo_pendiente == 0`) invoca `GET /cliente/packs/descargar/{detalleId}` $\rightarrow$ Sistema verifica propiedad del comprador y `descarga_habilitada == true` $\rightarrow$ Transfiere archivo por streaming sin buffering en RAM.
* **CU04 — Registrar Pedido Presencial (`EMPLEADO`/`ADMIN`):** Carga o selecciona cliente y productos en mostrador, aplica mismas reglas oficiales de tramos/precios, registra pago inicial ($\ge 50\%$ o $100\%$, en `EFECTIVO`/`MERCADO_PAGO`), descuenta stock físico y pasa a `CONFIRMADO` (o `SENADO`/`PAGADO_DISPONIBLE` si es digital puro).
* **CU05 — Gestionar Producción y Entrega (`EMPLEADO`/`ADMIN`):** Inspecciona pedido, visualiza alerta `"A Producir"` si `requiere_reposicion = true`, descarga diseños del cliente, avanza estados (`CONFIRMADO` $\rightarrow$ `EN_PRODUCCION` $\rightarrow$ `TERMINADO` con disparo de email `@Async` $\rightarrow$ `ENTREGADO`). *Excepción:* Bloquea `ENTREGADO` si `saldo_pendiente > 0`.
* **CU06 — Cobrar Saldo Pendiente en Caja (`EMPLEADO`/`ADMIN`):** Registra pago restante en `EFECTIVO` o `MERCADO_PAGO`, actualiza `saldo_pendiente = 0.00`, registra `registrado_por_id` y habilita entrega física y/o descarga digital.

---

## 7. GOBERNANZA DE INGENIERÍA (`AGENTS.md` + `atdd-tdd-aaa-specialist` + Hardening Producción)

1. **Ciclo Dual por Módulo:** Ningún módulo se implementa "del tirón". Se avanza estrictamente módulo por módulo según [`docs/ROADMAP-MODULOS-MVP-V3.md`](ROADMAP-MODULOS-MVP-V3.md):
   * **Fase 1 (ATDD):** Documentar `docs/requirements/<module-slug>/{requirement.md, atdd.md, implementation-plan.md}` con escenarios Gherkin (`# language: es`) y contratos de interfaz.
   * **STOP GATE:** Detenerse y solicitar aprobación explícita del usuario antes de crear o editar código en `src/`.
   * **Fase 2 (TDD RED):** Escribir tests unitarios/integración en `src/test/` bajo estructura obligatoria `// ARRANGE`, `// ACT`, `// ASSERT` y nomenclatura `should[ExpectedBehavior]_[WhenSpecificCondition]()`, ejecutando Maven y verificando fallo esperado.
   * **Fase 3 (TDD GREEN):** Implementar el código mínimo viable en `src/main/` hasta dejar la suite en verde.
   * **Fase 4 (TDD REFACTOR + Walkthrough):** Limpiar duplicación DRY, parametrizar casos repetidos (`@ParameterizedTest`), validar tipo + status + mensaje en `assertThrows`, redactar `walkthrough.md` y actualizar el estado en [`docs/ROADMAP-MODULOS-MVP-V3.md`](ROADMAP-MODULOS-MVP-V3.md).
2. **Hardening Obligatorio antes de Producción:**
   * **Rotación de Secretos:** Las credenciales reales de Mercado Pago y `jwt.secret` visibles en [`src/main/resources/application.properties`](../src/main/resources/application.properties) deben ser **rotadas inmediatamente** en el panel de Mercado Pago y reemplazadas por variables de entorno (`${MERCADOPAGO_ACCESS_TOKEN}`, `${MERCADOPAGO_WEBHOOK_SECRET}`, `${JWT_SECRET}`, `${DB_PASSWORD}`, `${STORAGE_S3_ACCESS_KEY}`, `${STORAGE_S3_SECRET_KEY}`, `${MAIL_PASSWORD}`).
   * **Perfiles de Ejecución:** Separar `application.properties` (base segura sin secretos), `application-dev.properties`, `application-test.properties` (H2/MySQL aislado + local storage + mail mock) y `application-prod.properties` (`spring.jpa.hibernate.ddl-auto=validate`, Flyway habilitado, Cookie `Secure=true`).
