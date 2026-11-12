# Requerimiento de Negocio — [SEG-01] Control de Acceso por Roles y Renderizado de Vistas

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjetas** | `[SEG-01] Niveles de acceso por Roles` / `[RNF-01] Vistas Web` |
| **Roles Evaluados** | `ADMIN`, `CAJERO`, `EMPLEADO`, Anónimo |
| **Módulo Funcional** | Seguridad, Autorización HTTP y Navegación |

---

## 2. Historia de Usuario Original

> **Como** Administrador de MZ Sublimaciones,  
> **necesito** garantizar el aislamiento estricto de los endpoints administrativos según el rol del usuario (`ADMIN`, `CAJERO`, `EMPLEADO`) y la disponibilidad HTTP de todas las vistas públicas y de gestión,  
> **para** proteger la información financiera, de clientes y de inventario frente a accesos no autorizados.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01 (Usuario Anónimo):** Toda solicitud no autenticada hacia `/api/pedidos`, `/api/pagos`, `/api/clientes`, `/api/insumos` o `/api/reportes/financiero` debe recibir `401 Unauthorized`.
2. **CA-02 (Rol `EMPLEADO`):** Puede acceder a `/api/pedidos` (`200 OK`), pero recibe `403 Forbidden` en `/api/pagos`, `/api/clientes`, `/api/insumos` y `/api/reportes/financiero`.
3. **CA-03 (Rol `CAJERO`):** Puede acceder a `/api/pedidos`, `/api/pagos` y `/api/clientes` (`200 OK`), pero recibe `403 Forbidden` en `/api/insumos` y `/api/reportes/financiero`.
4. **CA-04 (Rol `ADMIN`):** Posee acceso total (`200 OK`) a los 5 recursos administrativos (`/api/pedidos`, `/api/pagos`, `/api/clientes`, `/api/insumos`, `/api/reportes/financiero`).
5. **CA-05 (`[RNF-01]` Vistas):** Todas las rutas de vistas principales (`/`, `/catalogo-personalizado`, `/catalogo-general`, `/carrito`, `/editor`, `/perfil`, `/admin`) deben responder `200 OK`.
