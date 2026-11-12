# Requerimiento de Negocio — [WEB-01] Catálogo Online y Algoritmo de Precios Mayoristas

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[WEB-01] Catálogo Online y algoritmo de precios (Mayorista/Minorista)` |
| **Roles Autorizados** | Público / `CLIENTE` / `ADMIN` |
| **Módulo Funcional** | Catálogo Comercial y Motor de Precios |

---

## 2. Historia de Usuario Original

> **Como** Cliente comprador por volumen o Administrador de MZ Sublimaciones,  
> **necesito** que cada producto calcule automáticamente su precio unitario efectivo (`precioMayorista` vs `precio` minorista) según la cantidad solicitada y el mínimo mayorista configurado,  
> **para** garantizar transparencia comercial y cálculos exactos tanto en tienda como en el backend.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01:** Aplicar el precio minorista base cuando la cantidad solicitada es menor a `cantidadMinimaMayorista`.
2. **CA-02:** Aplicar `precioMayorista` cuando la cantidad solicitada es mayor o igual a `cantidadMinimaMayorista`.
3. **CA-03:** Mantener el precio minorista base si el producto no tiene un `precioMayorista` válido configurado (`null` o `<= 0`) o si `cantidadMinimaMayorista` es `null`.

---

## 4. Reglas de Negocio Derivadas

- **RN-01 (Condición Compuesta Mayorista):**  
  `Producto.getPrecioEfectivo(int cantidad)` retorna `precioMayorista` únicamente cuando `precioMayorista != null && precioMayorista > 0 && cantidadMinimaMayorista != null && cantidad >= cantidadMinimaMayorista`. En cualquier otro escenario, retorna `precio`.
