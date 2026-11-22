# Requerimiento de Negocio — [M12] Persistencia de Posición y Rotación de Estampa (`V6`) + Taller (`M07`)

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M12` |
| **Module Slug** | `v3-12-persistencia-posicion-taller-v6` |
| **Guía Maestra** | [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Dependencias** | `M05` (Checkout / `DetallePedidoArchivo`), `M07` (`TallerPedidoService`), `M11` (`✅ Completado`) |
| **Esquema DB** | Flyway `V6__m12_editor_geometria_estampa.sql` (6 columnas aditivas anulables en `detalle_pedido_archivos`). |

---

## 2. Historias de Usuario

1. **HU-01 — Como Cliente que finaliza una compra personalizada,**  
   **necesito** que el checkout envíe y persista en base de datos la posición exacta (`pos_x_pct`, `pos_y_pct`), ángulo de rotación (`angulo_grados`), medidas físicas (`ancho_cm`, `alto_cm`) y calidad DPI (`dpi_calculado`) elegidos en el editor,  
   **para** garantizar que el taller estampe la prenda exactamente donde la diseñé.

2. **HU-02 — Como Operador de Taller (`EMPLEADO` o `ADMIN`),**  
   **necesito** visualizar las especificaciones geométricas de colocación de cada archivo (`FRENTE`, `ESPALDA`, `UNICA`) en la Cola de Taller (`/api/pedidos/taller/{id}` y panel de pedidos),  
   **para** saber con precisión posición, rotación, tamaño físico en centímetros y resolución antes de bajar e imprimir el original.

3. **HU-03 — Como Equipo de Ingeniería / QA (`atdd-tdd-aaa-specialist`),**  
   **necesito** migración Flyway `V6` idempotente, validación estricta `400 BAD_REQUEST` ante coordenadas fuera de rango y retrocompatibilidad completa con archivos sin geometría (`null`),  
   **para** no romper packs digitales, subidas directas legadas ni el ocultamiento financiero al `EMPLEADO` (`RNF01`).

---

## 3. Criterios de Aceptación

### `CA-01` — Migración Flyway `V6` y Entidad `DetallePedidoArchivo`
1. Existe [`V6__m12_editor_geometria_estampa.sql`](../../../src/main/resources/db/migration/V6__m12_editor_geometria_estampa.sql) añadiendo de forma idempotente en `detalle_pedido_archivos`: `pos_x_pct DECIMAL(6,2) NULL`, `pos_y_pct DECIMAL(6,2) NULL`, `angulo_grados DECIMAL(6,2) NULL DEFAULT 0.00`, `ancho_cm DECIMAL(6,2) NULL`, `alto_cm DECIMAL(6,2) NULL` y `dpi_calculado INT NULL`.
2. [`DetallePedidoArchivo.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/DetallePedidoArchivo.java) mapea las `6` columnas respetando `precision = 6, scale = 2` en `BigDecimal` e `Integer` en `dpiCalculado`.

### `CA-02` — Validación y Persistencia en Checkout Online / Mostrador Presencial
1. [`CheckoutArchivoRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CheckoutArchivoRequest.java) extiende su contrato aceptando los `6` campos opcionales y conserva un constructor de `5` argumentos para total compatibilidad.
2. [`PedidoAcreditacionSupport.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoAcreditacionSupport.java) (`validarGeometriaArchivo` + `toDetalleArchivoEntity`) valida en `CheckoutProService` y `PedidoPresencialService`:
   - `posXPct`, `posYPct` $\in [0, 100]$ cuando no son `null`.
   - `anguloGrados` $\in [-180, 180]$ cuando no es `null`.
   - `anchoCm`, `altoCm` $\in (0, 200]$ cuando no son `null`.
   - `dpiCalculado` $\in [0, 10000]$ cuando no es `null`.
   - Ante violación responde `400 BAD_REQUEST` sin crear el pedido ni invocar Mercado Pago; los valores válidos se escalan a `2` decimales (`HALF_UP`).

### `CA-03` — Exposición en Cola de Taller (`M07`) sin Fuga Financiera (`RNF01`)
1. [`TallerArchivoDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerArchivoDto.java) (`@JsonInclude(NON_NULL)`) expone `posXPct`, `posYPct`, `anguloGrados`, `anchoCm`, `altoCm`, `dpiCalculado` junto a un constructor compatible de `7` argumentos.
2. [`TallerPedidoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/TallerPedidoService.java) mapea la geometría escalada en `GET /api/pedidos/taller/{id}` manteniendo ocultos `costoTotal`, `gananciaEstimada` y `costoUnitarioAplicado` para `Rol.EMPLEADO`.

### `CA-04` — Extracción Frontend hacia Checkout Web (`carrito-estado.js`)
1. [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js) (`extraerArchivosV3Item`) adjunta `contentType`, `tamanoBytes` y geometría (`posXPct`, `posYPct`, `anguloGrados`, `anchoCm`, `altoCm`, `dpiCalculado`) al payload de `POST /api/publico/checkout/mercadopago`, manteniéndose 100% compatible con `CartStorageQuotaTest`.

### `CA-05` — Visualización Segura de Especificaciones de Taller en Panel `/admin` (`pedidos.js`)
1. [`pedidos.js`](../../../src/main/resources/static/js/pedidos.js) consulta `GET /api/pedidos/taller/{id}` al abrir el cajón del pedido (`openPedidoDrawer`) y renderiza la guía de estampado (`Cara`, `Posición X/Y %`, `Rotación °`, `Tamaño cm`, `DPI`, enlace privado de descarga) exclusivamente mediante nodos DOM + `textContent` (sin inyección XSS).

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Campos Anulables Retrocompatibles):** Subidas directas desde el modal o pedidos anteriores a `V6` mantienen geometría `null` y siguen funcionando sin errores.
* **RN-02 (Preservación M10/M11):** No se alteran los archivos del lienzo del editor (`editor-diseno.*`, `editor-escalas.js`, `editor-flujo.js`).
* **RN-03 (Stop Gate M12 -> M13):** Detenerse al completar `M12` para aprobación antes de iniciar `M13`.
