# Propuestas de UX/UI, Flujos y Lógica de Negocio — MZ Sublimaciones v3.1

Este documento consolida las correcciones de inconsistencias detectadas en la especificación inicial y propone mejoras concretas de **UX/UI** y **flujo de negocio** orientadas a un MVP estable en producción (Thymeleaf + Bootstrap 5 + Vanilla JS modular).

---

## 1. Auditoría y Resolución de Contradicciones de Negocio

| Hallazgo Detectado | Riesgo en Producción | Resolución Adoptada en v3.1 |
| :--- | :--- | :--- |
| **Seña 50% o Total 100% universal (físico, digital y mixto)** | Regla confirmada por el negocio: el cliente no debe estar restringido por modalidad al elegir cómo iniciar su pago. | Tanto en **físicos, digitales puros (`DIGITAL_PACK`) como mixtos**, el cliente elige libremente pagar **Seña 50%** o **Total 100%**. Como resguardo comercial unificado, la entrega física (`ENTREGADO`) y la descarga del `.rar` (`descarga_habilitada = true`) se desbloquean únicamente cuando `saldo_pendiente == 0.00`, con botón online en `"Mis Pedidos"` para saldar el 50% restante. |
| **Simplificación RBAC a 3 roles (`ADMIN`, `EMPLEADO`, `CLIENTE`)** | Un rol intermedio de caja (`CAJERO`) agrega complejidad que el negocio aún no necesita. | Se elimina el rol `CAJERO` del diseño y código legado. El rol `EMPLEADO` asume taller, carga rápida en mostrador y cobro de saldos en caja, manteniendo ocultos los costos, ganancias y reportes financieros exclusivos de `ADMIN`. |
| **Estampa `Frente + espalda (2 hojas A4)` vs 1 solo archivo:** El modelo solo preveía un `url_archivo_cliente`. | Imposibilidad de adjuntar diseño frontal y dorsal por separado en una misma prenda. | Se introduce `DetallePedidoArchivo` con columna `cara` (`UNICA`, `FRENTE`, `ESPALDA`) manteniendo UX simple para 1 cara o 2 caras según la estampa elegida. |
| **Descuento de stock sin vínculo a variante/talle:** `Producto` no distinguía talle/color en `DetallePedido`. | Descontar del producto padre sin saber qué talle S/M/L/XL o color quedó negativo. | Cada `DetallePedido` almacena `insumo_base_id` (talle/color exacto seleccionado) y `tarifa_estampado_id`. |
| **Cálculo monetario con `double` y Base64 en MySQL:** Código actual usa `double` y `@Lob LONGTEXT`. | Errores de redondeo contable en reportes y colapso de almacenamiento/RAM con `.rar` y fotos pesadas. | Migración integral a **`BigDecimal` (`DECIMAL(12,2)`)** y **`ObjectStorageService` con streaming** (Local / S3). |

---

## 2. Propuestas UX/UI — Tienda Pública y Portal del Cliente (`CLIENTE`)

### 2.1. Configurador Guiado de Personalización (`RF03`)
En lugar de un formulario plano con campos técnicos ambiguos, el configurador de producto personalizado debe dividirse en **4 pasos claros con retroalimentación de precio en vivo**:
1. **Paso 1 — Técnica y Prenda:** Selector con micro-copy explicativo para evitar errores de compra:
   * **Sublimación:** *"Telas poliéster/modal blancas o claras. ¡Suma unidades al descuento por cantidad (5+ y 10+ u.)!"*
   * **DTF Full Color:** *"Algodón y colores variados. Estampa de alta definición sin mínimo de unidades."*
2. **Paso 2 — Color y Talle (`InsumoBase`):** Pills visuales de color y selector de talle. Si el stock es $0$ o menor al pedido, mostrar etiqueta informativa amigable (**`"Disponible bajo producción"`**) en lugar de bloquear el botón de agregar al carrito (alineado a la política `"A Producir"`).
3. **Paso 3 — Tamaño de Estampa (`TarifaEstampado`):** Tarjetas clicables mostrando medida en cm y precio unitario vigente. Al elegir **`Frente + espalda (2 hojas A4)`**, el paso 4 despliega automáticamente **dos zonas de carga** (`Archivo Frente` y `Archivo Espalda`).
4. **Paso 4 — Subida Directa a Object Storage y Notas:** Dropzone con barra de progreso real (`JPG`, `PNG`, `PDF`), previsualización ligera (sin guardar Base64 en `localStorage` para evitar `QuotaExceededError`) y campo `notas_diseno` con sugerencias rápidas (*ej. "Centrado en el pecho a 4 dedos del cuello"*).

### 2.2. Barra Dinámica de Escalas en el Carrito (`RF04`)
Para aprovechar al máximo la regla de acumulación $Q_{\text{sub}}$:
* Mostrar un **indicador visual de progreso** en la cabecera del carrito:
  * *"Tienes **3 prendas de Sublimación**. ¡Agrega **2 más** (de cualquier talle o estampa) y baja automáticamente al **Precio Semi-mayorista (5-9 u.)**!"*
  * Al llegar a 5: *"¡Tramo Semi-mayorista activado! Agrega **5 más** para acceder al **Precio Mayorista (10+ u.)**."*
* Mostrar un **badge aclaratorio** en líneas `TAZA`, `TEXTIL_DTF` y `DIGITAL_PACK` (*"No acumula para escala Sublimación"*) para evitar reclamos o confusión en el cliente sobre el cálculo del total.
* Mostrar en cada línea el precio unitario tachado vs. el tramo aplicado y el ahorro total obtenido.

### 2.3. Checkout Transparente y Gestión de Expectativas (`RF05`)
* **Elección libre de modalidad de pago (Sin restricciones por tipo de producto):**
  * Ya sea un carrito **solo físico**, **solo digital (`DIGITAL_PACK`)** o **mixto**, el checkout presenta siempre dos tarjetas grandes y claras:
    1. **Pagar Seña 50% ahora:** muestra el importe de la seña y el saldo restante (50%) a completar antes del retiro/entrega o antes de habilitar la descarga digital.
    2. **Pagar Total 100%:** liquida el pedido en un paso (si es digital puro, habilita la descarga de inmediato tras acreditarse el webhook).
* **Aviso de Flujo Directo a Taller:** Nota visible antes del botón *"Pagar con Mercado Pago"*: *"Las prendas pasan directamente a producción con el archivo adjunto al acreditarse el pago (sin instancia previa de aprobación de mockup). Verificá resolución y notas antes de confirmar."*

### 2.4. Portal `"Mis Pedidos"` y Sección `"Mis Descargas"` (`RF07`)
* Pestaña/filtro rápido **"Mis Descargas Digitales"** dentro de `/perfil` que agrupa todos los `DIGITAL_PACK` comprados:
  * Si `saldo_pendiente == 0.00` (`PAGADO_DISPONIBLE`): muestra el botón directo de descarga del `.rar`/`.zip`/`.pdf` en 1 clic.
  * Si fue señado al 50% (`SENADO` / `saldo_pendiente > 0.00`): muestra el badge **"Señado 50% — Pendiente de saldo para habilitar descarga"** junto al botón **"Pagar Saldo 50% con Mercado Pago"** para saldar online y desbloquear la descarga al instante.
* Línea de tiempo visual por pedido físico (`Pendiente de Seña` $\rightarrow$ `Confirmado` $\rightarrow$ `En Producción` $\rightarrow$ `Terminado` $\rightarrow$ `Entregado`) con código de pedido, fecha estimada de entrega y botón de pago online de saldo restante si aplica.

---

## 3. Propuestas UX/UI — Panel Interno (`EMPLEADO` y `ADMIN`)

### 3.1. Vista Taller (`EMPLEADO` y `ADMIN`) — `RF09`
* **Pestañas rápidas por estado:** `Confirmados (Cola)` | `En Producción` | `Terminados (Listos)` | `Entregados` | `Con Reposición Pendiente`.
* **Badge Crítico `"A Producir / Sin Stock"`:** Resaltado en rojo cuando `Pedido.requiere_reposicion == true` para que taller sepa qué prendas requieren reposición de insumo antes de cortar/estampar.
* **Panel de Detalle de Pedido:** Muestra tabla por unidad con Técnica (`SUBLIMACION`/`DTF`), Estampa (`medida_cm`), Talle/Color, Notas de diseño y botones directos **`Descargar Archivo(s)`** (respetando `FRENTE` y `ESPALDA`).
* **Guardrail de Entrega (`RF10`):** Si `saldo_pendiente > 0`, el botón **`Marcar como Entregado`** aparece deshabilitado con tooltip explícito: *"Bloqueado: Saldo pendiente de $X. Debe cobrarse en Caja antes de entregar."*

### 3.2. Módulo Mostrador & Caja (`EMPLEADO` y `ADMIN`) — `RF08` & `RF10`
* **Punto de Venta Rápido (Mostrador):** Reutiliza exactamente el mismo endpoint de cálculo de precios/tramos (`PricingEngineService`) que la tienda web, garantizando cero discrepancias entre mostrador y web. Permite buscar cliente por teléfono/email o crear uno express (`walk-in`) y registrar el pago inicial (50% o 100%) en `EFECTIVO` o `MERCADO_PAGO`.
* **Vista Caja / Cobro de Saldos:** Buscador por código de pedido o cliente mostrando `Total`, `Pagado`, `Saldo Pendiente` y botones rápidos (`Cobrar Saldo Total` o monto parcial $\ge$ seña 50%). *(Nota: la vista del `EMPLEADO` nunca expone costos de insumos ni márgenes de ganancia).*

### 3.3. Dashboard Financiero, Tarifas y Stock (`ADMIN`) — `RF06`, `RF11`, `RF12`
* **KPIs Financieros Reales:** Ingresos Cobrados (efectivo vs MP), Facturación Total, Costo Total Insumos, **Ganancia Neta Real (`total - costo_total`)** y Saldos Pendientes por Cobrar.
* **Centro de Alertas Unificado:** Lista accionable con dos bloques:
  1. **Stock Negativo (Pedidos "A Producir"):** Muestra exactamente cuántas unidades faltan reponer por talle/color.
  2. **Stock Bajo Mínimo (`stock_actual <= stock_minimo`):** Incluye consumibles (resmas, tintas, rollos DTF) con acceso rápido a reposición o baja manual.
* **Editor de Tarifas y Packs Digitales:** Tabla editable de `TarifaEstampado` (Sublimación y DTF) y formulario dedicado de `DIGITAL_PACK` con subida streaming de `.rar` + portada y barra de progreso real.

---

## 4. Diagramas de Flujo Clave

### 4.1. Regla de Pago en Checkout (Físico, Digital y Mixto — Elección Libre)
```mermaid
flowchart TD
    A["Carrito del Cliente (Físico, Digital o Mixto)"] --> B{"Elección del Cliente"}
    B -->|"Seña 50%"| C["Paga 50% Total en Mercado Pago"]
    B -->|"Total 100%"| D["Paga 100% Total en Mercado Pago"]
    C --> E["Webhook MP Acreditado"]
    D --> E
    E --> F{"Tipo de Pedido"}
    F -->|"Digital Puro + 100%"| G["Estado: PAGADO_DISPONIBLE + Habilita Descarga"]
    F -->|"Digital Puro + 50%"| H["Estado: SENADO (Descarga bloqueada hasta pagar 50% restante)"]
    H -->|"Paga Saldo 50% (MP o Caja)"| G
    F -->|"Físico / Mixto"| I["Estado: CONFIRMADO + Descuenta Stock"]
    I --> J{"saldo_pendiente == 0?"}
    J -->|"Sí (100%)"| K["Habilita Descarga Digital (si hay) + Permite ENTREGADO"]
    J -->|"No (50%)"| L["Descarga y ENTREGADO bloqueados hasta saldar 50% restante"]
```

### 4.2. Máquina de Estados de Pedidos
```mermaid
stateDiagram-v2
    [*] --> PENDIENTE_PAGO : Pedido Digital Puro
    PENDIENTE_PAGO --> SENADO : Webhook MP / Caja 50% (Descarga bloqueada)
    PENDIENTE_PAGO --> PAGADO_DISPONIBLE : Webhook MP / Caja 100% (Habilita descarga)
    SENADO --> PAGADO_DISPONIBLE : Paga Saldo 50% (Habilita descarga)
    PENDIENTE_PAGO --> CANCELADO : Expirado / Cancelado

    [*] --> PENDIENTE_SENA : Pedido Físico o Mixto Web
    PENDIENTE_SENA --> CONFIRMADO : Webhook MP >= 50% (Descuenta Stock + Email)
    PENDIENTE_SENA --> CANCELADO : Expirado / Cancelado (Sin reposicion)
    [*] --> CONFIRMADO : Pedido Presencial con Pago >= 50%

    CONFIRMADO --> EN_PRODUCCION : Taller inicia trabajo
    CONFIRMADO --> CANCELADO : Cancela Admin (Restituye Stock)
    EN_PRODUCCION --> TERMINADO : Taller finaliza (Email Automatico)
    EN_PRODUCCION --> CANCELADO : Cancela Admin (Restituye Stock)
    TERMINADO --> ENTREGADO : Solo si saldo_pendiente == 0
```

### 4.3. Flujo Seguro de Object Storage (Público vs. Privado Anti-IDOR)
```mermaid
flowchart LR
    U["Cliente / Admin"] -->|"Foto Catálogo / Portada"| PUB["Prefijo Público (public/)"]
    U -->|"Diseño Cliente (JPG/PNG/PDF)"| PRIV1["Prefijo Privado (private/disenos-clientes/)"]
    A["Admin CRUD Pack"] -->|"Pack (.rar/.zip/.pdf) vía Streaming"| PRIV2["Prefijo Privado (private/packs-digitales/)"]

    COMP["Cliente Comprador"] -->|"GET /cliente/packs/descargar/{detalleId}"| AUTH{"Valida JWT Cookie + Propiedad + descarga_habilitada"}
    AUTH -->|"Autorizado"| STREAM["Streaming InputStream desde ObjectStorageService"]
    AUTH -->|"Ajeno o Impago"| DENY["HTTP 403 / 409 Bloqueado"]
```
