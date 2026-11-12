# Requerimiento de Negocio — [STK-01] Control de Stock, Etiquetas y Variantes de Producto

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[STK-01] Módulo CRUD para Control de Stock de Insumos` |
| **Roles Autorizados** | `ADMIN` |
| **Módulo Funcional** | Inventario, Catálogo y Variantes |

---

## 2. Historia de Usuario Original

> **Como** Administrador de MZ Sublimaciones,  
> **necesito** administrar el stock, categorías, etiquetas de clasificación (`personalizable`, `basico`, `disenoListo`, `remera`, `taza`) y variantes por color con fotografía en el modelo unificado `Producto`,  
> **para** mantener sincronizados el inventario interno del taller y la publicación en el catálogo online sin duplicidad de tablas.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01:** Permitir crear y actualizar insumos/productos con categoría, stock, mínimo, unidad, proveedor y precio en un modelo unificado (`Producto`).
2. **CA-02:** Sincronizar las etiquetas de catálogo (`personalizable`, `basico`, `disenoListo`, `remera`, `taza`) y exigir al menos una etiqueta activa cuando se envían flags explícitos.
3. **CA-03:** Gestionar variantes por color (`fotosPorColor`) creando entidades `ProductoVariante` asociadas al producto.
4. **CA-04:** Controlar la visibilidad pública (`publicado`) respetando actualizaciones parciales (`publicarEnTienda == null`) y bloqueando la publicación cuando el stock es cero (`stock <= 0`).

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

- **RN-01 (Etiqueta Mínima Obligatoria):**  
  Si en la solicitud se informan flags de etiquetas y todos son `false`, el servicio debe rechazar la operación con `IllegalArgumentException("Debe seleccionar al menos una etiqueta para el producto")`.
- **RN-02 (Protección ante Publicación Sin Stock):**  
  Aunque el administrador envíe `publicarEnTienda = true`, si `cantidad <= 0`, el producto debe persistirse con `publicado = false`.
- **RN-03 (Preservación en Guardados Parciales):**  
  Si se actualiza un producto enviando `publicarEnTienda = null`, su estado actual de publicación (`publicado`) debe mantenerse intacto mientras se sincronizan sus demás atributos (precio, stock, categoría).
- **RN-04 (Despublicación Explícita):**  
  Si se envía `publicarEnTienda = false`, el producto debe quedar con `publicado = false`.
