# Guía de Verificación y Walkthrough de Aceptación — [WEB-01]

**Módulo:** Algoritmo de Precios Mayorista / Minorista (`web-01-catalogo-precios-mayoristas`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-01-catalogo-precios-mayoristas/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-01-catalogo-precios-mayoristas/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-01-catalogo-precios-mayoristas/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio / Regla | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01, RN-01** | Precio minorista cuando cantidad < mínimo mayorista (`1, 5, 9`). | `ProductoPrecioTest.shouldReturnRetailPrice_whenQuantityIsBelowWholesaleMinimum` *(Parametrizado x3)* | ✅ Verificado |
| **CA-02, RN-01** | Precio mayorista cuando cantidad >= mínimo mayorista (`10, 25, 50`). | `ProductoPrecioTest.shouldReturnWholesalePrice_whenQuantityMeetsOrExceedsMinimum` *(Parametrizado x3)* | ✅ Verificado |
| **CA-03, RN-01** | Precio minorista cuando `precioMayorista` es `null`, `0.0` o negativo. | `ProductoPrecioTest.shouldReturnRetailPrice_whenWholesalePriceIsNullOrNonPositive` *(Parametrizado x3)* | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=ProductoPrecioTest"
```

### Salida Observada en Terminal

```text
[INFO] Running com.analista.mzsublimaciones.ProductoPrecioTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
