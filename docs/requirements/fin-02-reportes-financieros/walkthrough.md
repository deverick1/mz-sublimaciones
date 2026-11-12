# Guía de Verificación y Walkthrough de Aceptación — [FIN-02]

**Módulo:** Reportes Financieros y Estadísticas de Ventas (`fin-02-reportes-financieros`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-02-reportes-financieros/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-02-reportes-financieros/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-02-reportes-financieros/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio / Regla | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01, CA-02, CA-03, RN-01** | Indicadores globales (`totalIngresos`, `totalSenias`, `totalPendiente`, `totalFacturado`), desglose por método y series temporales. | `ReporteServiceTest.shouldCalculateFinancialTotalsAndTimeSeries_whenActiveOrdersAndPaymentsExist` | ✅ Verificado |
| **RN-02** | Exclusión de pedidos `cancelado` y `pendiente_pago` en saldos pendientes y facturación. | `ReporteServiceTest.shouldExcludeCancelledAndUnpaidWebOrders_whenCalculatingPendingAndBilledTotals` | ✅ Verificado |
| **RN-03** | Normalización de métodos nulos, vacíos o en blanco bajo la clave `"Otro"`. | `ReporteServiceTest.shouldGroupPaymentUnderOtherCategory_whenPaymentMethodIsNullOrBlank` *(Parametrizado x3)* | ✅ Verificado |
| **RN-05** | Retorno de reporte en cero sin movimientos manteniendo la estructura temporal. | `ReporteServiceTest.shouldReturnZeroedIndicatorsAndEmptyMethodMap_whenNoOrdersOrPaymentsExist` | ✅ Verificado |
| **CA-04** | Respuesta HTTP `200 OK` en `GET /api/reportes/financiero`. | `ReporteControllerTest.shouldReturnOkWithFinancialReport_whenObtenerReporteFinancieroCalled` | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=ReporteServiceTest,ReporteControllerTest"
```

### Salida Observada en Terminal

```text
[INFO] Running com.analista.mzsublimaciones.ReporteControllerTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.analista.mzsublimaciones.ReporteServiceTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
