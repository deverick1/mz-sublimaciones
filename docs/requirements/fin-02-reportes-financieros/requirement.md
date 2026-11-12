# Requerimiento de Negocio — [FIN-02] Reportes Financieros y Estadísticas de Ventas

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[FIN-02] Reportes Financieros y Estadísticas de Ventas` |
| **Lista Actual** | `Backlog` / Implementado en Fase 5 |
| **Roles Autorizados** | `ADMIN` |
| **Módulo Funcional** | Finanzas, Contabilidad y Analítica |

---

## 2. Historia de Usuario Original

> **Como** Administrador de MZ Sublimaciones,  
> **necesito** visualizar un reporte financiero consolidado con los ingresos reales cobrados, las señas recibidas, los saldos pendientes de cobro y la evolución temporal de ventas (diaria, semanal y mensual),  
> **para** conocer el estado contable real del taller y tomar decisiones financieras basadas en datos reales.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01:** Calcular y exponer los indicadores financieros clave: *Total Ingresos Cobrados*, *Total Señas Recibidas*, *Total Saldos Pendientes* y *Total Facturado*.
2. **CA-02:** Desglosar el monto total cobrado agrupado por método de pago (`Efectivo`, `Transferencia`, `Mercado Pago`, `Otro`).
3. **CA-03:** Generar las series temporales de evolución de cobros para los últimos 7 días (`ventasDiarias`), las últimas 4 semanas (`ventasSemanales`) y los 12 meses del año en curso (`ventasMensuales`).
4. **CA-04:** Exponer los datos mediante el endpoint seguro `GET /api/reportes/financiero` restringido exclusivamente al rol `ADMIN`.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

- **RN-01 (Cálculo de Señas Activas):**  
  El indicador `totalSenias` suma únicamente aquellos pagos vinculados a pedidos cuyo `saldoRestante` sea estrictamente mayor a cero (`saldoRestante > 0.00`). Cuando un pedido se cancela en su totalidad (`saldoRestante == 0.00`), sus pagos dejan de computarse como "seña pendiente de completar" y forman parte únicamente de `totalIngresos`.
- **RN-02 (Exclusión de Pedidos Cancelados y Abandonos Web):**  
  Los pedidos con estado operativo `"cancelado"` o `"pendiente_pago"` (carritos web abandonados sin confirmación de pago ni transferencia) **no deben sumarse** en `totalPendiente` ni en `totalFacturado`.
- **RN-03 (Normalización de Método de Pago Nulo o Vacío):**  
  Si un registro de pago carece de método definido (`null` o cadena en blanco), el agrupador `cobrosPorMetodo` debe clasificarlo bajo la clave `"Otro"`.
- **RN-04 (Redondeo Monetario a Dos Decimales):**  
  Todos los importes totales, agrupaciones por método y puntos de series temporales deben redondearse a 2 decimales (`Math.round(valor * 100.0) / 100.0`).
- **RN-05 (Estado Inicial sin Movimientos):**  
  Cuando no existen pedidos ni pagos registrados en la base de datos, el reporte debe retornar todos sus acumuladores en `0.0`, el mapa `cobrosPorMetodo` vacío, y las listas `ventasDiarias` (7 elementos), `ventasSemanales` (4 elementos) y `ventasMensuales` (12 elementos) inicializadas con montos en `0.0`.
