# Especificación ATDD y Contratos de Prueba — [SEG-01]

**Módulo:** Control de Acceso por Roles y Vistas (`seg-01-control-acceso-roles`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [SEG-01] Autorización Granular por Roles y Disponibilidad de Vistas
  Como Administrador de MZ Sublimaciones
  Quiero validar la matriz de permisos de cada rol sobre las APIs administrativas y la carga de vistas
  Para evitar filtraciones de datos financieros o de inventario

  @security @anonimo
  Esquema del escenario: Bloqueo de APIs administrativas para usuarios no autenticados
    Dado que el usuario no ha iniciado sesión
    Cuando realiza una petición GET a "<endpoint>"
    Entonces el sistema responde con estado HTTP 401 Unauthorized

    Ejemplos:
      | endpoint                 |
      | /api/pedidos             |
      | /api/pagos               |
      | /api/clientes            |
      | /api/insumos             |
      | /api/reportes/financiero |

  @security @empleado
  Esquema del escenario: Matriz de acceso para el rol EMPLEADO
    Dado que el usuario está autenticado con el rol "EMPLEADO"
    Cuando realiza una petición GET a "<endpoint>"
    Entonces el sistema responde con el código HTTP esperado <status>

    Ejemplos:
      | endpoint                 | status |
      | /api/pedidos             | 200    |
      | /api/pagos               | 403    |
      | /api/clientes            | 403    |
      | /api/insumos             | 403    |
      | /api/reportes/financiero | 403    |

  @security @cajero
  Esquema del escenario: Matriz de acceso para el rol CAJERO
    Dado que el usuario está autenticado con el rol "CAJERO"
    Cuando realiza una petición GET a "<endpoint>"
    Entonces el sistema responde con el código HTTP esperado <status>

    Ejemplos:
      | endpoint                 | status |
      | /api/pedidos             | 200    |
      | /api/pagos               | 200    |
      | /api/clientes            | 200    |
      | /api/insumos             | 403    |
      | /api/reportes/financiero | 403    |

  @security @admin
  Esquema del escenario: Acceso total para el rol ADMIN
    Dado que el usuario está autenticado con el rol "ADMIN"
    Cuando realiza una petición GET a "<endpoint>"
    Entonces el sistema responde con estado HTTP 200 OK

    Ejemplos:
      | endpoint                 |
      | /api/pedidos             |
      | /api/pagos               |
      | /api/clientes            |
      | /api/insumos             |
      | /api/reportes/financiero |

  @rnf @vistas
  Esquema del escenario: Renderizado correcto de vistas Thymeleaf principales
    Cuando un visitante navega a la ruta "<ruta>"
    Entonces el servidor responde con estado HTTP 200 OK

    Ejemplos:
      | ruta                    |
      | /                       |
      | /catalogo-personalizado |
      | /catalogo-general       |
      | /carrito                |
      | /editor                 |
      | /perfil                 |
      | /admin                  |
```

---

## 2. Matriz de Trazabilidad ATDD -> Tests Parametrizados (AAA)

| Criterio | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- |
| **CA-01** | `SecurityAccessTest` | `shouldReturnUnauthorized_whenUnauthenticatedUserRequestsAdminEndpoint(String endpoint)` *(`@ParameterizedTest` `@ValueSource`)* |
| **CA-02** | `SecurityAccessTest` | `shouldEnforceEmpleadoAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus)` *(`@ParameterizedTest` `@CsvSource`)* |
| **CA-03** | `SecurityAccessTest` | `shouldEnforceCajeroAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus)` *(`@ParameterizedTest` `@CsvSource`)* |
| **CA-04** | `SecurityAccessTest` | `shouldAllowAccess_whenAdminRequestsAdminEndpoint(String endpoint)` *(`@ParameterizedTest` `@ValueSource`)* |
| **CA-05** | `ViewRenderingTest` | `shouldRenderViewWithOkStatus_whenRouteIsRequested(String route)` *(`@ParameterizedTest` `@ValueSource`)* |
