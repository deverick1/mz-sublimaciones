# Requerimiento de Negocio — [M03] Motor de Precios (`BigDecimal`), Carrito Dinámico & Personalización

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M03` |
| **Module Slug** | `v3-03-motor-precios-carrito-personalizacion` |
| **Referencias Spec / ADR** | `RF03`, `RF04`, `CU01` (pre-checkout), `RNF01`, `RNF04`, `ADR-001.1`, `ADR-001.4` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) · [`PROPUESTAS-UX-UI-Y-FLUJO-NEGOCIO-V3.md`](../../PROPUESTAS-UX-UI-Y-FLUJO-NEGOCIO-V3.md) |
| **Roles Autorizados** | Público / `CLIENTE` (cotización pública sin costos, variantes disponibles sin costos, subida privada de diseños) · `ADMIN` / `EMPLEADO` (descarga streaming autenticada de diseños privados en taller; reutilización del motor en mostrador `M06`) |
| **Dependencias** | `M01` (`✅ Completado`) · `M02` (`✅ Completado`) |
| **Módulo Funcional** | Motor de Cálculo Contable `BigDecimal`, Acumulación de Tramos $Q_{\text{sub}}$, Configurador Guiado y Storage Privado de Diseños |

---

## 2. Historias de Usuario

1. **HU-01 — Como Cliente (`CLIENTE` / visitante) que quiere personalizar productos (`RF03`),**  
   **necesito** seleccionar desde un configurador guiado la técnica (`SUBLIMACION` o `DTF`), el talle/color disponible en `InsumoBase` (mostrando etiqueta `"Disponible bajo producción"` si el stock actual es menor o igual a cero sin bloquearme), el tamaño de estampa oficial (`TarifaEstampado`), adjuntar 1 archivo (`UNICA`) o 2 archivos (`FRENTE` + `ESPALDA` cuando elijo `Frente + espalda`) en formato `JPG`/`PNG`/`PDF` hacia `ObjectStorageService` privado y agregar `notas_diseno`,  
   **para** evitar errores de personalización y no saturar `localStorage` ni MySQL con cadenas Base64 pesadas.

2. **HU-02 — Como Cliente (`CLIENTE` / visitante) que arma su carrito (`RF04`),**  
   **necesito** visualizar los precios recalculados en vivo por el backend usando `BigDecimal`, acumulando todas las prendas de `TEXTIL_SUBLIMACION` mezcladas para alcanzar los tramos $1\text{-}4$, $5\text{-}9$ y $\ge 10$ (sin que `TEXTIL_DTF`, `TAZA` ni `DIGITAL_PACK` alteren esa suma), con barra de progreso hacia el próximo tramo, ahorro total y desglose de Seña 50% vs. Total 100%,  
   **para** conocer con transparencia cuánto pago hoy y cómo optimizar mi compra antes del checkout.

3. **HU-03 — Como Equipo de Operación (`ADMIN` y `EMPLEADO`) en tienda, mostrador y taller,**  
   **necesito** que el backend posea un único motor oficial (`PricingEngineService`) capaz de emitir tanto la cotización pública (sin costos ni ganancias) como el snapshot contable interno (`costoUnitarioAplicado`, `costoTotal`, `gananciaEstimada`) para futuros pedidos (`M05`/`M06`/`M08`), y que los diseños adjuntos por clientes residan en `private/disenos-clientes/` accesibles únicamente vía streaming autenticado en taller,  
   **para** garantizar cero discrepancias entre web y mostrador, proteger los archivos de clientes y evitar cualquier fuga de márgenes internos.

---

## 3. Criterios de Aceptación

### `CA-01` — Motor de Precios `PricingEngineService`: Acumulación $Q_{\text{sub}}$ y Matriz 3.4 A (`SUBLIMACION`)
1. Toda operación aritmética en `PricingEngineService` debe ejecutarse exclusivamente en **`BigDecimal`** con escala de `2` decimales y redondeo **`RoundingMode.HALF_UP`** (`RNF04`). Queda prohibido el uso de `double` o `float` para calcular subtotales, ahorros, costos, señas o totales.
2. El cálculo del carrito ejecuta dos pasadas:
   - **Pasada 1 (Cálculo de $Q_{\text{sub}}$):** Suma `item.cantidad` únicamente para ítems cuya naturaleza corresponde a **Textil Sublimación** (`Producto.tipo == TipoProducto.FISICO_PERSONALIZADO`, `Producto.categoriaComercial == CategoriaProducto.TEXTIL` y técnica efectiva `TecnicaEstampado.SUBLIMACION`).
   - Los ítems mezclados de distintos productos textiles, talles, colores o distintos tamaños de estampa (`Logo bolsillo`, `Logo chico`, `Media hoja`, `Hoja A4 completa`, `Frente + espalda`) **sí acumulan juntos** en $Q_{\text{sub}}$.
   - **Exclusión estricta:** `TEXTIL_DTF`, `TAZA`, `FISICO_LISO` y `DIGITAL_PACK` **NUNCA** suman unidades a $Q_{\text{sub}}$.
3. **Resolución de Tramo Sublimación (`TramoSublimacion`):**
   - Si $Q_{\text{sub}} = 0 \rightarrow$ `NINGUNO` (`siguienteTramo = null`, `faltanParaSiguienteTramo = 0`).
   - Si $1 \le Q_{\text{sub}} \le 4 \rightarrow$ `TRAMO_1_MINORISTA` (aplica `TarifaEstampado.precioTramo1`; `siguienteTramo = TRAMO_2_SEMI_MAYORISTA`, `faltanParaSiguienteTramo = 5 - Q_sub`).
   - Si $5 \le Q_{\text{sub}} \le 9 \rightarrow$ `TRAMO_2_SEMI_MAYORISTA` (aplica `TarifaEstampado.precioTramo2`; `siguienteTramo = TRAMO_3_MAYORISTA`, `faltanParaSiguienteTramo = 10 - Q_sub`).
   - Si $Q_{\text{sub}} \ge 10 \rightarrow$ `TRAMO_3_MAYORISTA` (aplica `TarifaEstampado.precioTramo3`; `siguienteTramo = null`, `faltanParaSiguienteTramo = 0`).
4. **Cobertura exacta de Matriz 3.4 A:**
   | Estampa | Medida | Costo Interno (`BigDecimal`) | Tramo 1 (`1-4`) | Tramo 2 (`5-9`) | Tramo 3 (`10+`) |
   | :--- | :--- | :---: | :---: | :---: | :---: |
   | `Logo bolsillo` | `8 x 8` | `8542.00` | `11000.00` | `9500.00` | `9000.00` |
   | `Logo chico` | `10 x 10` | `8567.00` | `11000.00` | `9500.00` | `9000.00` |
   | `Media hoja` | `21 x 14.8` | `8710.00` | `11200.00` | `9700.00` | `9200.00` |
   | `Hoja A4 completa` | `21 x 29.7` | `8920.00` | `11500.00` | `10000.00` | `9500.00` |
   | `Frente + espalda` | `2 hojas A4` | `11840.00` | `15000.00` | `13500.00` | `12800.00` |
5. El ahorro de línea en Sublimación se calcula como `(precioTramo1 - precioUnitarioAplicado) * cantidad` y el campo `requiereDosCaras` resulta `true` cuando `tarifa.nombreEstampa` corresponde a `"Frente + espalda"` (case-insensitive).

---

### `CA-02` — Precios Fijos: Matriz 3.4 B (`DTF`), Tazas/Lisos y Packs Digitales
1. **Textil DTF (`FISICO_PERSONALIZADO` + `TEXTIL` + `DTF`):**
   - Aplica precio unitario fijo `TarifaEstampado.precioTramo1` independientemente de la cantidad en carrito (sin escala por volumen) y costo interno `TarifaEstampado.costoInsumoTotal`.
   - Verifica exactamente las 5 tarifas de la **Matriz 3.4 B**:
     | Estampa | `entran_por_metro` | Costo Total Insumo | Precio Final (`precio_tramo_1`) |
     | :--- | :---: | :---: | :---: |
     | `Logo chico` | `12` | `13917.00` | `17375.00` |
     | `Pecho / A4` | `6` | `15833.00` | `20250.00` |
     | `Grande` | `4` | `17750.00` | `23125.00` |
     | `Espalda` | `2` | `23500.00` | `31750.00` |
     | `Pedido mínimo (1 remera = 1m)` | `1` | `35000.00` | `49000.00` |
   - Marca `acumulaSublimacion = false` y `requiereDosCaras = false`.
2. **Tazas y Productos Físicos Lisos (`FISICO_LISO`, o `TAZA`):**
   - Precio unitario: `Producto.precioFijo` (con fallback `BigDecimal.valueOf(Producto.getPrecio())` únicamente si `precioFijo` es `null` y `precio > 0`).
   - Costo interno unitario: `Producto.costoFijo`, sino `InsumoBase.costoUnitario` (si hay insumo vinculado o seleccionado), sino `0.00`.
   - Marca `acumulaSublimacion = false`. Evalua stock contra `InsumoBase.stockActual` (si hay `insumoBase`) o `Producto.stock`, marcando `disponibleBajoProduccion = true` cuando `stock < cantidad` (sin bloquear la cotización).
3. **Packs Digitales (`DIGITAL_PACK`):**
   - Precio unitario: `Producto.precioFijo` (fallback `precio > 0`).
   - Costo interno unitario: `Producto.costoFijo != null ? costoFijo : 0.00`.
   - Marca siempre `acumulaSublimacion = false`, `requiereDosCaras = false` y `disponibleBajoProduccion = false`.
4. **Coherencia técnica/producto:**
   - Si se envía un `FISICO_PERSONALIZADO` de categoría `TEXTIL` sin `tarifaEstampadoId` $\rightarrow$ `400 Bad Request`.
   - Si se envía `tecnica` explícita distinta a `tarifa.getTecnica()` (ej. `DTF` con tarifa de `SUBLIMACION`) $\rightarrow$ `400 Bad Request`.
   - Si se envía `tarifaEstampadoId` para un producto `DIGITAL_PACK` o `FISICO_LISO` $\rightarrow$ `400 Bad Request`.

---

### `CA-03` — Cotización Interna vs. Pública & Regla Seña 50% / Total 100%
1. **`PricingEngineService.cotizarInterno(CotizacionCarritoRequest)`:**
   - Retorna `CotizacionCarritoInterna` con `items` (`CotizacionItemInterno`, incluyendo `costoUnitarioAplicado` y `costoSubtotal`), `cantidadTotalUnidades`, `cantidadSublimacionTotal`, `tramoSublimacionAplicado`, `total`, `costoTotal`, `gananciaEstimada = total.subtract(costoTotal)`, `montoSena50` y `saldoRestanteConSena50`.
2. **Endpoint Público `POST /api/publico/carrito/cotizar`:**
   - Accesible para público anónimo y cualquier usuario autenticado (`permitAll` bajo `/api/publico/**`).
   - Retorna `CotizacionCarritoPublicaResponse` que **omite absolutamente cualquier campo de costo interno o ganancia** (`costoUnitarioAplicado`, `costoSubtotal`, `costoTotal`, `gananciaEstimada`).
   - Incluye metadata útil para UI: `cantidadSublimacionTotal` ($Q_{\text{sub}}$), `tramoSublimacionAplicado`, `faltanParaSiguienteTramo`, `siguienteTramoSublimacion`, `mensajeProgresoSublimacion`, `ahorroTotalSublimacion`, `total`, `montoSena50` y `saldoRestanteConSena50`.
   - Cálculo exacto de Seña 50% universal (`M03`/`M05`):
     - `montoSena50 = total.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP)`
     - `saldoRestanteConSena50 = total.subtract(montoSena50).setScale(2, RoundingMode.HALF_UP)`
     - Garantiza siempre `montoSena50 + saldoRestanteConSena50 == total`.

---

### `CA-04` — Validaciones de Borde y Errores Tipados en Cotización
1. `request == null` o `items` nulo/vacío $\rightarrow$ `400 Bad Request` (`"El carrito debe contener al menos un ítem para cotizar"`).
2. Ítem con `productoId == null` o `cantidad == null || cantidad < 1` $\rightarrow$ `400 Bad Request`.
3. `Producto`, `TarifaEstampado` o `InsumoBase` inexistente por ID $\rightarrow$ `404 Not Found`.
4. `Producto` inactivo (`!activo`), `TarifaEstampado` inactiva (`!activo`), o `InsumoBase` inactivo/consumible (`!activo || esConsumible`) $\rightarrow$ `409 Conflict`.
5. `FISICO_LISO` / `TAZA` / `DIGITAL_PACK` sin precio positivo configurado $\rightarrow$ `409 Conflict`.

---

### `CA-05` — Subida Segura de Diseños de Clientes a `ObjectStorageService` Privado (`UNICA`/`FRENTE`/`ESPALDA`)
1. `DisenoClienteService` reemplaza al almacenamiento público de `LocalDisenoStorage` para nuevas subidas de personalización, persistiendo en **`ObjectStorageService`** con **`StorageVisibility.PRIVATE`** y carpeta **`"disenos-clientes"`** (generando claves `private/disenos-clientes/<uuid>.<ext>`).
2. Reglas de validación por archivo:
   - Archivo obligatorio no vacío (`400 Bad Request`).
   - Tamaño máximo `10 MB` por archivo (`10 * 1024 * 1024` bytes; `400 Bad Request` si excede).
   - Validación estricta por **magic bytes** reales (`PNG`, `JPEG` o `PDF`), ignorando extensiones falsas o MIME manipulados (`400 Bad Request`).
   - Para `PNG` y `JPEG`: verificación decodificable mediante `ImageIO` y resolución máxima de `50_000_000` píxeles (`400 Bad Request`).
   - Sanitización del nombre original (`nombreOriginal`).
3. **`POST /api/publico/disenos/upload`:**
   - Acepta multipart `file` y parámetro opcional `cara` (`UNICA` por defecto; acepta `UNICA`, `FRENTE`, `ESPALDA` case-insensitive; si recibe un valor inválido responde `400 Bad Request`).
   - Retorna `200 OK` con `DisenoClienteUploadResponse`: `storageKey`, alias retrocompatible `clave` (igual a `storageKey`), `cara`, `nombreOriginal`, alias retrocompatible `nombre`, `contentType` y `tamanoBytes`.
4. **`POST /api/publico/disenos/upload-doble-cara`:**
   - Exige ambos multiparts obligatorios (`frente` y `espalda`).
   - Sube el primero con `CaraDiseno.FRENTE` y el segundo con `CaraDiseno.ESPALDA`.
   - **Atomicidad:** si falla la validación o subida de `espalda`, elimina de inmediato el objeto `frente` recién subido (`objectStorageService.deleteIfExists(...)`) para evitar archivos huérfanos en Object Storage.

---

### `CA-06` — Seguridad Anti-Exposición de Diseños Privados y Streaming Autenticado de Taller
1. Ningún objeto almacenado bajo prefijo `private/` (`private/disenos-clientes/...` o `private/packs-digitales/...`) puede servirse desde endpoints públicos (`/api/publico/disenos/{clave}` o `/storage/public/**`).
   - Si alguien intenta invocar `GET /api/publico/disenos/...` solicitando una clave privada o con path traversal (`..`), el controlador rechaza la petición (`403 Forbidden` para `private/...` y `400 Bad Request` para traversal). Se mantiene soporte únicamente para claves legadas planas anteriores a `M03` hasta completar la transición en `M05`/`M07`.
2. **Endpoint de Taller `GET /api/pedidos/disenos/privado?storageKey=...`:**
   - Protegido bajo regla `/api/pedidos/**` en `SecurityConfig`: accesible únicamente para **`ADMIN`** y **`EMPLEADO`** (`401 Unauthorized` para anónimo, `403 Forbidden` para `CLIENTE`).
   - Valida que `storageKey` comience obligatoriamente por `private/disenos-clientes/` y no contenga `..` ni barras invertidas (`400 Bad Request` si intenta leer `private/packs-digitales/` u otra ruta arbitraria).
   - Abre un `StoredObject` desde `ObjectStorageService.openStream(storageKey)` y lo transmite como `StreamingResponseBody` con `Content-Type` real y `Cache-Control: no-store`.

---

### `CA-07` — Variantes Públicas Sin Costos & Actualización UI Configurador + Carrito Dinámico
1. **`GET /api/publico/insumos-disponibles`:**
   - Filtro opcional `?categoria=TEXTIL_SUBLIMACION|TEXTIL_DTF|TAZA` (si se pasa `CONSUMIBLE` rechaza `400 Bad Request`).
   - Retorna `List<InsumoVariantePublicaDto>` solo de insumos activos con `esConsumible == false`, exponiendo únicamente `id`, `nombre`, `categoria`, `talle`, `color` y `disponibleBajoProduccion` (`stockActual <= 0`). **Nunca expone `costoUnitario`, `stockActual` exacto ni `stockMinimo`.**
2. **Storefront Thymeleaf + Vanilla JS Modular (`modal-detalle-producto.html`, `detalle-producto.js`, `catalogo.js`, `tienda/carrito.html`, `carrito.js`, `carrito-estado.js`):**
   - El modal de detalle/configurador consulta tarifas públicas (`/api/publico/tarifas`) y variantes disponibles (`/api/publico/insumos-disponibles`) para permitir elegir técnica (`SUBLIMACION` / `DTF`), variante/talle/color (mostrando aviso amigable `"Disponible bajo producción"` si aplica), tamaño de estampa y zona de carga de archivo (`UNICA` o `FRENTE` + `ESPALDA` para `Frente + espalda`), subiendo vía `fetch` y guardando en `mz_cart` **únicamente `storageKey` y metadata** (cero Base64).
   - La página `/carrito` muestra barra dinámica de progreso $Q_{\text{sub}}$ obtenida desde `POST /api/publico/carrito/cotizar`, badge `"No acumula para escala Sublimación"` en DTF/Taza/Digital, comparación de precio lista vs. tramo aplicado, ahorro total, y tarjetas informativas de Seña 50% vs. Total 100%.
   - Mantiene 100% compatibilidad de firma y cuota con `CartStorageQuotaTest` (incluyendo entornos Node VM sin `fetch`) y supera `node --check` en `ViewRenderingTest`.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

* **RN-01 (Precisión Contable `BigDecimal`):** Todo monto monetario usa `BigDecimal` redondeado con `RoundingMode.HALF_UP` a 2 decimales. Se prohíbe `double`/`float` en el motor de precios.
* **RN-02 (Aislamiento estricto de $Q_{\text{sub}}$):** Únicamente las prendas textiles personalizables con técnica `SUBLIMACION` acumulan unidades en $Q_{\text{sub}}$; `DTF`, `TAZA`, `FISICO_LISO` y `DIGITAL_PACK` jamás alteran el tramo de sublimación.
* **RN-03 (Politica "A Producir" en Cotización):** Tener `stockActual <= 0` o inferior a la cantidad solicitada nunca impide cotizar ni agregar al carrito productos físicos; solo informa `disponibleBajoProduccion = true`.
* **RN-04 (Doble Cara para `Frente + espalda`):** Cuando la tarifa elegida es `Frente + espalda`, la UI y los contratos indican `requiereDosCaras = true` para solicitar los dos archivos (`FRENTE` y `ESPALDA`), con subida atómica sin huérfanos en Object Storage.
* **RN-05 (Privacidad de Diseños de Clientes):** Todo archivo subido en `M03` va al prefijo `private/disenos-clientes/` y no es descargable desde `/api/publico/**` ni `/storage/public/**`; solo `ADMIN` y `EMPLEADO` pueden leerlo por streaming autenticado.
* **RN-06 (Cero Fuga de Costos Internos):** Los DTOs públicos (`CotizacionCarritoPublicaResponse`, `CotizacionItemPublicoDto`, `InsumoVariantePublicaDto`) no contienen campos de costo, margen o stock numérico interno.
* **RN-07 (No-Regresión en Carrito y Contratos Previos):** `DisenoService`, `CheckoutService` y `PedidoService` existentes no se rompen en `M03` (su migración completa al nuevo flujo de pedidos ocurrirá en `M05`/`M07`); `CartStorageQuotaTest` y `ViewRenderingTest` deben seguir 100% verdes.

---

## 5. Requerimientos No Funcionales y Restricciones Técnicas

1. **Sin nueva migración SQL obligatoria:** El esquema `V2` en Flyway ya dispone de `insumos_base`, `tarifas_estampado` y columnas v3.1 de `productos`. (`DetallePedido` y `DetallePedidoArchivo` corresponden a `M05`).
2. **Streaming en descarga de taller:** `GET /api/pedidos/disenos/privado` transmite bytes mediante `StreamingResponseBody` desde `ObjectStorageService.openStream(key)` cerrando el recurso automáticamente sin cargar archivos grandes completos en memoria cuando se usa S3 o disco local.
3. **Sintaxis JS y SSR:** Toda vista Thymeleaf renderiza `HTTP 200` y todo módulo JS en `src/main/resources/static/js/` supera `node --check` sin errores.
