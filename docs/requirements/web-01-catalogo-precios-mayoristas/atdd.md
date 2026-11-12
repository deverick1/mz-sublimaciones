# Especificación ATDD y Contratos de Prueba — [WEB-01]

**Módulo:** Algoritmo de Precios Mayorista / Minorista (`web-01-catalogo-precios-mayoristas`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [WEB-01] Algoritmo de Precios Efectivos Mayorista y Minorista
  Como Cliente o Administrador de MZ Sublimaciones
  Quiero que el cálculo de precio unitario efectivo aplique descuentos mayoristas al alcanzar el umbral
  Para obtener cotizaciones consistentes por volumen de compra

  Antecedentes:
    Dado que el producto tiene precio minorista 5000.00, precio mayorista 4000.00 y mínimo mayorista 10

  @happy-path @minorista
  Esquema del escenario: Aplicación de precio minorista por debajo del umbral mayorista
    Cuando se consulta el precio efectivo para una cantidad de <cantidad> unidades
    Entonces el precio unitario efectivo debe ser 5000.00 pesos

    Ejemplos:
      | cantidad |
      | 1        |
      | 5        |
      | 9        |

  @happy-path @mayorista
  Esquema del escenario: Aplicación de precio mayorista al alcanzar o superar el umbral
    Cuando se consulta el precio efectivo para una cantidad de <cantidad> unidades
    Entonces el precio unitario efectivo debe ser 4000.00 pesos

    Ejemplos:
      | cantidad |
      | 10       |
      | 25       |
      | 50       |

  @edge-case @sin-mayorista
  Esquema del escenario: Mantenimiento de precio minorista cuando el precio mayorista es nulo o no positivo
    Dado que el producto tiene precioMayorista <precio_mayorista_invalido> y mínimo mayorista 10
    Cuando se consulta el precio efectivo para 50 unidades
    Entonces el precio unitario efectivo debe mantenerse en 5000.00 pesos

    Ejemplos:
      | precio_mayorista_invalido |
      | null                      |
      | 0.0                       |
      | -500.0                    |
```

---

## 2. Matriz de Trazabilidad ATDD -> Tests Unitarios Parametrizados (AAA)

| Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- |
| **CA-01, RN-01** | `ProductoPrecioTest` | `shouldReturnRetailPrice_whenQuantityIsBelowWholesaleMinimum(int quantity)` *(`@ParameterizedTest` `@ValueSource`)* |
| **CA-02, RN-01** | `ProductoPrecioTest` | `shouldReturnWholesalePrice_whenQuantityMeetsOrExceedsMinimum(int quantity)` *(`@ParameterizedTest` `@ValueSource`)* |
| **CA-03, RN-01** | `ProductoPrecioTest` | `shouldReturnRetailPrice_whenWholesalePriceIsNullOrNonPositive(Double invalidWholesalePrice)` *(`@ParameterizedTest` `@NullSource` + `@ValueSource`)* |
