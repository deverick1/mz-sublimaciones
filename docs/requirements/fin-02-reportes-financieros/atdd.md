# Especificación ATDD y Contratos de Prueba — [FIN-02]

**Módulo:** Reportes Financieros y Estadísticas de Ventas  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [FIN-02] Reportes Financieros y Estadísticas de Ventas
  Como Administrador de MZ Sublimaciones
  Quiero consultar el balance financiero consolidado y las series de evolución de cobros
  Para auditar los ingresos reales, las señas activas y las cuentas por cobrar del taller

  # ============================================================================
  # CAMINOS FELICES (HAPPY PATHS)
  # ============================================================================

  @happy-path @indicadores @series-temporales
  Escenario: Generación de reporte financiero con pedidos activos, señas y pagos por distintos métodos
    Dado que existen los siguientes pedidos en el sistema:
      | ID | Estado     | Monto    | Saldo Restante | Pagado |
      | 1  | produccion | 10000.00 | 5000.00        | false  |
      | 2  | terminado  | 8000.00  | 0.00           | true   |
    Y existen los siguientes pagos asentados:
      | ID  | Pedido ID | Monto   | Método        | Fecha      |
      | 101 | 1         | 5000.00 | Mercado Pago  | HOY        |
      | 102 | 2         | 8000.00 | Transferencia | HOY - 2d   |
    Cuando el administrador solicita el reporte financiero
    Entonces el total de ingresos cobrados debe ser 13000.00 pesos
    Y el total de señas de pedidos activos debe ser 5000.00 pesos
    Y el total de saldo pendiente por cobrar debe ser 5000.00 pesos
    Y el total facturado en pedidos confirmados debe ser 18000.00 pesos
    Y el desglose de cobros por método debe registrar 5000.00 en "Mercado Pago" y 8000.00 en "Transferencia"
    Y la serie de ventas diarias debe contener 7 períodos con 5000.00 pesos en el día de hoy
    Y la serie de ventas semanales debe contener 4 períodos
    Y la serie de ventas mensuales debe contener 12 períodos

  # ============================================================================
  # CASOS DE BORDE Y REGLAS DE NEGOCIO (EDGE CASES)
  # ============================================================================

  @edge-case @regla-negocio @exclusion-estados
  Escenario: Exclusión de pedidos cancelados y carritos web en pendiente_pago de los saldos por cobrar
    Dado que existen los siguientes pedidos no consolidados:
      | ID | Estado         | Monto    | Saldo Restante |
      | 3  | cancelado      | 15000.00 | 15000.00       |
      | 4  | pendiente_pago | 9000.00  | 9000.00        |
    Y no existen pagos registrados
    Cuando el administrador solicita el reporte financiero
    Entonces el total de saldo pendiente por cobrar debe ser 0.00 pesos
    Y el total facturado debe ser 0.00 pesos
    Y el total de ingresos cobrados debe ser 0.00 pesos

  @edge-case @regla-negocio @sin-movimientos
  Escenario: Generación de reporte en cero cuando no existen pedidos ni pagos
    Dado que el repositorio de pedidos y el repositorio de pagos están vacíos
    Cuando el administrador solicita el reporte financiero
    Entonces todos los indicadores globales deben valer 0.00 pesos
    Y el mapa de cobros por método debe estar vacío
    Y las series temporales deben mantener su estructura de 7 días, 4 semanas y 12 meses en 0.00 pesos

  @edge-case @regla-negocio @metodo-nulo
  Esquema del escenario: Clasificación bajo categoría "Otro" cuando el pago tiene método nulo o en blanco
    Dado que existe un pago de 3500.00 pesos con método "<metodo_invalido>"
    Cuando el administrador solicita el reporte financiero
    Entonces el desglose de cobros por método debe acumular 3500.00 pesos bajo la clave "Otro"

    Ejemplos:
      | metodo_invalido |
      | null            |
      |                 |
      | "   "           |
```

---

## 2. Contratos de Interfaz y DTOs

### 2.1. Contrato de Salida (`ReporteFinancieroDto`)
```java
public record ReporteFinancieroDto(
    double totalIngresos,
    double totalSenias,
    double totalPendiente,
    double totalFacturado,
    Map<String, Double> cobrosPorMetodo,
    List<PeriodoVentaDto> ventasDiarias,
    List<PeriodoVentaDto> ventasSemanales,
    List<PeriodoVentaDto> ventasMensuales
) {
    public record PeriodoVentaDto(String label, double monto) {}
}
```

### 2.2. Firmas de Servicio y Controlador
- **Servicio:** `public ReporteFinancieroDto generarReporteFinanciero()` en [`ReporteService.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Service/ReporteService.java)
- **Controlador REST:** `GET /api/reportes/financiero` -> `public ResponseEntity<ReporteFinancieroDto> obtenerReporteFinanciero()` en [`ReporteController.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Controller/ReporteController.java)

---

## 3. Matriz de Trazabilidad ATDD -> Tests Unitarios (AAA)

| Criterio / Regla | Escenario Gherkin | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- | :--- |
| **CA-01, CA-02, CA-03, RN-01** | Generación de reporte financiero con pedidos activos, señas y pagos | `ReporteServiceTest` | `shouldCalculateFinancialTotalsAndTimeSeries_whenActiveOrdersAndPaymentsExist()` |
| **RN-02** | Exclusión de pedidos cancelados y `pendiente_pago` | `ReporteServiceTest` | `shouldExcludeCancelledAndUnpaidWebOrders_whenCalculatingPendingAndBilledTotals()` |
| **RN-05** | Reporte en cero cuando no hay movimientos | `ReporteServiceTest` | `shouldReturnZeroedIndicatorsAndEmptyMethodMap_whenNoOrdersOrPaymentsExist()` |
| **RN-03** | Clasificación como `"Otro"` para método nulo o vacío | `ReporteServiceTest` | `shouldGroupPaymentUnderOtherCategory_whenPaymentMethodIsNullOrBlank(String invalidMethod)` |
| **CA-04** | Exposición en endpoint `/api/reportes/financiero` | `ReporteControllerTest` | `shouldReturnOkWithFinancialReport_whenObtenerReporteFinancieroCalled()` |
