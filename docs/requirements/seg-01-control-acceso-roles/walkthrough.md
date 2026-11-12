# Guía de Verificación y Walkthrough de Aceptación — [SEG-01]

**Módulo:** Control de Acceso por Roles y Renderizado de Vistas (`seg-01-control-acceso-roles`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/seg-01-control-acceso-roles/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/seg-01-control-acceso-roles/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/seg-01-control-acceso-roles/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Usuario no autenticado recibe `401 Unauthorized` en las 5 APIs administrativas. | `SecurityAccessTest.shouldReturnUnauthorized_whenUnauthenticatedUserRequestsAdminEndpoint` *(Parametrizado x5)* | ✅ Verificado |
| **CA-02** | Rol `EMPLEADO` accede a `/api/pedidos` (`200`) y recibe `403` en finanzas/clientes/stock. | `SecurityAccessTest.shouldEnforceEmpleadoAccessMatrix_whenEndpointIsRequested` *(Parametrizado x5)* | ✅ Verificado |
| **CA-03** | Rol `CAJERO` accede a `/api/pedidos`, `/api/pagos`, `/api/clientes` (`200`) y recibe `403` en stock/reportes. | `SecurityAccessTest.shouldEnforceCajeroAccessMatrix_whenEndpointIsRequested` *(Parametrizado x5)* | ✅ Verificado |
| **CA-04** | Rol `ADMIN` accede con `200 OK` a todas las APIs administrativas. | `SecurityAccessTest.shouldAllowAccess_whenAdminRequestsAdminEndpoint` *(Parametrizado x5)* | ✅ Verificado |
| **CA-05** | Las 7 vistas principales públicas y administrativas responden `200 OK`. | `ViewRenderingTest.shouldRenderViewWithOkStatus_whenRouteIsRequested` *(Parametrizado x7)* | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=SecurityAccessTest,ViewRenderingTest"
```

### Salida Observada en Suite Completa (`./mvnw.cmd test`)

```text
[INFO] Running com.analista.mzsublimaciones.SecurityAccessTest
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.analista.mzsublimaciones.ViewRenderingTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
```
