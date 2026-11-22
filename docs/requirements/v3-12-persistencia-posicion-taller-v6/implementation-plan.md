# Plan de Implementación Técnica — [M12] Persistencia de Posición/Rotación (`V6`) + Taller (`M07`)

**Módulo:** `M12` (`v3-12-persistencia-posicion-taller-v6`)  
**Estado Actual:** 🔄 En ejecución modular controlada (ATDD $\rightarrow$ TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR)  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M12)

| Área Auditada | Estado Actual | Brecha a Resolver en `M12` |
| :--- | :--- | :--- |
| **Tabla `detalle_pedido_archivos` (`V4`)** | Solo guarda `cara`, `storage_key`, `nombre_original`, `content_type`, `tamano_bytes`. | Agregar `V6__m12_editor_geometria_estampa.sql` idempotente y 6 campos JPA en `DetallePedidoArchivo.java`. |
| **Checkout Request & Validación** | `CheckoutArchivoRequest` no recibe coordenadas ni ángulo. | Extender a 11 campos (+ constructor 5-arg), validar rango en `PedidoAcreditacionSupport.validarGeometriaArchivo(...)` y persistir en `toDetalleArchivoEntity(...)`. |
| **Taller API & Admin UI** | `TallerArchivoDto` no incluye geometría y `pedidos.js` no consulta `/api/pedidos/taller/{id}`. | Extender `TallerArchivoDto` a 13 campos (+ constructor 7-arg), mapear en `TallerPedidoService` y renderizar especificaciones en `pedidos.js` sin riesgo XSS. |
| **Payload Checkout Frontend** | `carrito-estado.js` `extraerArchivosV3Item` envía `contentType: null`, `tamanoBytes: null` y sin `geometria`. | Mapear `geometria*`, `contentType*` y `tamanoBytes*` al armar `archivos`. |

---

## 2. Diagrama Entidad-Relación de Extensión (`erDiagram`)

```mermaid
erDiagram
    PEDIDO_ITEMS ||--o{ DETALLE_PEDIDO_ARCHIVOS : contiene
    DETALLE_PEDIDO_ARCHIVOS {
        bigint id PK
        int pedido_item_id FK
        varchar cara
        varchar storage_key UK
        varchar nombre_original
        varchar content_type
        bigint tamano_bytes
        decimal pos_x_pct "nullable [0..100]"
        decimal pos_y_pct "nullable [0..100]"
        decimal angulo_grados "nullable [-180..180]"
        decimal ancho_cm "nullable cm reales"
        decimal alto_cm "nullable cm reales"
        int dpi_calculado "nullable DPI"
    }
```

---

## 3. Plan Detallado por Fases TDD

1. **Fase 1 — TDD RED:** Crear [`EditorGeometriaTallerM12Test.java`](../../../src/test/java/com/analista/mzsublimaciones/EditorGeometriaTallerM12Test.java) cubriendo persistencia, validación parametrizada `400`, exposición en servicio/controlador de taller sin costos, extracción en `carrito-estado.js` y presencia de `V6` + panel `pedidos.js`. Confirmar fallo RED esperado.
2. **Fase 2 — TDD GREEN:**
   - Crear [`V6__m12_editor_geometria_estampa.sql`](../../../src/main/resources/db/migration/V6__m12_editor_geometria_estampa.sql).
   - Actualizar [`DetallePedidoArchivo.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/DetallePedidoArchivo.java), [`CheckoutArchivoRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CheckoutArchivoRequest.java) y [`TallerArchivoDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerArchivoDto.java).
   - Actualizar [`PedidoAcreditacionSupport.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoAcreditacionSupport.java), [`CheckoutProService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/CheckoutProService.java), [`PedidoPresencialService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoPresencialService.java) y [`TallerPedidoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/TallerPedidoService.java).
   - Actualizar [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js) y [`pedidos.js`](../../../src/main/resources/static/js/pedidos.js).
3. **Fase 3 — TDD REFACTOR & Cierre M12:** Correr `./mvnw.cmd test` completo (incluyendo Flyway `V6` real sobre `mz_2026`), redactar `walkthrough.md`, actualizar [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) y **detenerse en STOP GATE** antes de `M13`.
