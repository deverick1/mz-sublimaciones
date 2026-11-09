# Plan de Implementación Técnica — [FIN-01] Formulario de Registro de Pagos

**Rol:** Arquitecto de Software Senior  
**Especificación Base:** [`docs/requirements/FIN-01-formulario-registro-pagos.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/FIN-01-formulario-registro-pagos.md) / [`FIN-01-formulario-registro-pagos.feature`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/FIN-01-formulario-registro-pagos.feature)  
**Copia en Repositorio:** [`docs/PLAN-FIN-01-formulario-registro-pagos.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/PLAN-FIN-01-formulario-registro-pagos.md)  
**Walkthrough Proyectado:** `docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md`

---

## 1. Descripción del Objetivo y Análisis de Brecha (Gap Analysis)

El objetivo de **[FIN-01]** es permitir al Cajero/Administrador registrar manualmente cobros parciales (seña mínima del 50%) o totales (cancelación de saldo restante) de un pedido, ya sea en **Efectivo** o **Transferencia**, recibidos en el **Taller** o vía **WhatsApp**, manteniendo la integridad contable del saldo restante y el ciclo de vida financiero del pedido.

### Estado Actual vs. Estado Objetivo

| Dimensión | Estado Actual en el Código | Brecha Identificada para `[FIN-01]` |
| :--- | :--- | :--- |
| **Entidad [`Pedido`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pedido.java)** | Solo posee `double monto`, `String estado` (operativo) y `boolean pagado`. | Carece de `saldoRestante` (`Double`) y `estadoFinanciero` (`"Pendiente de pago"`, `"Señado"`, `"Pagado"`). |
| **Entidad [`Pago`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pago.java)** | Solo posee `id`, `cliente`, `pedido`, `monto`, `metodo`, `fecha`. | Carece de `referenciaComprobante` (`String`, obligatorio en transferencias), `canal` (`"Taller"` / `"WhatsApp"`) y `comprobante` (imagen opcional en Base64 que `pagos.js` ya enviaba pero la entidad ignoraba). |
| **Lógica de Negocio** | [`PagoController`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Controller/PagoController.java) invoca directamente a `pagoRepository.save(pago)` sin validaciones ni actualización del pedido. | Se requiere un servicio transaccional **`PagoService`** con bloqueo pesimista (`findByIdForUpdate`) sobre el pedido, que aplique **CA-02**, **CA-03**, **CA-04** y **RN-01 a RN-04**, además de recalcular saldos al eliminar pagos. |
| **UI / UX Admin** | [`pagos.html`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/resources/templates/admin/secciones/pagos.html) exige elegir cliente primero, no muestra saldo restante ni campo de Nro. de comprobante/referencia ni canal, y [`paneles-detalle.html`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/resources/templates/admin/componentesAdmin/paneles-detalle.html) no permite abrir el registro rápido de pago desde el detalle del pedido. | Acceso rápido desde el drawer del pedido (**CA-01**), selección directa de pedido con visualización de monto total/saldo/seña mínima, campo de referencia para transferencias (**RN-04**), canal de recepción y validación accesible. |
| **Pruebas ATDD** | No existen pruebas para el módulo de pagos (`PagoServiceTest` / `PagoControllerTest`). | Cobertura completa de los escenarios Gherkin (Happy Paths y Edge Cases con los mensajes exactos de validación). |

---

## 2. User Review Required (Decisiones de Arquitectura)

> [!IMPORTANT]
> **1. Persistencia del documento de Plan y Walkthrough en `/docs`:**  
> Siguiendo tu instrucción, este plan queda resguardado en [`docs/PLAN-FIN-01-formulario-registro-pagos.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/PLAN-FIN-01-formulario-registro-pagos.md) y, una vez aprobada y completada la implementación, el informe de cierre y validación se guardará en `docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md`.

> [!NOTE]
> **2. Compatibilidad retroactiva de pedidos existentes en Base de Datos:**  
> Dado que el proyecto utiliza `spring.jpa.hibernate.ddl-auto=update`, al agregar `saldo_restante` y `estado_financiero` en la tabla `pedidos`, los registros históricos podrían tener `NULL` en dichas columnas. Para evitar cualquier inconsistencia sin requerir intervención manual obligatoria:
> - [`Pedido`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pedido.java) inicializará y resolverá de forma segura valores por defecto (`saldoRestante = pagado ? 0.0 : monto` y `estadoFinanciero = pagado ? "Pagado" : "Pendiente de pago"`).
> - Adicionalmente, se incluirá un script SQL idempotente `src/main/resources/db/migraciones/V2__fin01_pagos_y_saldos.sql` siguiendo el estándar de `V1__limpiar_esquema.sql`.

> [!NOTE]
> **3. Relación entre Estado Financiero (`Señado` / `Pagado`) y Estado Operativo (`produccion`):**  
> En el Escenario 1 del Gherkin:
> - Al registrar la seña del 50%, el `estadoFinanciero` pasa a `"Señado"`, `pagado` se mantiene en `false`, y el pedido queda **habilitado para pasar a `"produccion"`** cuando el administrador lo confirma (mientras que un pedido con `saldoRestante == monto` y sin seña no ha cumplido aún el requisito financiero inicial). En [`PedidoService.confirmar()`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Service/PedidoService.java#L142-L198) mantendremos la compatibilidad con los tests existentes (`PedidoServiceTest`) y sincronizaremos `confirmarPagoMercadoPago()` para que deje `saldoRestante = 0.0` y `estadoFinanciero = "Pagado"`.

---

## 3. Diseño Arquitectónico y Diagramas

### 3.1. Máquina de Estados Financieros del Pedido

```mermaid
stateDiagram-v2
    [*] --> PendienteDePago : Creación de Pedido (pagado = false, saldoRestante = monto)
    [*] --> Pagado : Creación de Pedido pagado (pagado = true, saldoRestante = 0.00)

    state "Pendiente de pago" as PendienteDePago
    state "Señado" as Seniado
    state "Pagado" as Pagado

    PendienteDePago --> Seniado : Pago >= 50% del total y < 100%\n(saldoRestante = monto - pago, pagado = false)
    PendienteDePago --> Pagado : Pago == 100% del total\n(saldoRestante = 0.00, pagado = true)
    Seniado --> Seniado : Pago parcial adicional (0 < pago < saldoRestante)\n(saldoRestante -= pago, pagado = false)
    Seniado --> Pagado : Pago == saldoRestante\n(saldoRestante = 0.00, pagado = true)
```

### 3.2. Flujo de Secuencia Transaccional (`POST /api/pagos`)

```mermaid
sequenceDiagram
    autonumber
    actor Cajero
    participant UI as Panel Admin (pagos.js / pedidos.js)
    participant Ctrl as PagoController
    participant Svc as PagoService
    participant PedRepo as PedidoRepository
    participant PagoRepo as PagoRepository

    Cajero->>UI: Completa formulario (Desde Detalle Pedido o Caja)
    UI->>Ctrl: POST /api/pagos (RegistrarPagoRequest JSON)
    Ctrl->>Svc: registrarPago(request)
    activate Svc
    Svc->>Svc: Validar campos obligatorios (CA-02, RN-03, RN-04)
    Svc->>PedRepo: findByIdForUpdate(pedidoId) [PESSIMISTIC_WRITE]
    PedRepo-->>Svc: Pedido bloqueado
    Svc->>Svc: Calcular saldoActual con BigDecimal (escala 2)
    Svc->>Svc: Validar RN-02 (monto <= saldoActual)
    Svc->>Svc: Si primer pago (sin pagos previos), validar RN-01 (monto >= 50% total)
    Svc->>PagoRepo: save(Pago)
    Svc->>Svc: Actualizar Pedido (saldoRestante, estadoFinanciero, pagado)
    Svc->>PedRepo: save(Pedido)
    Svc-->>Ctrl: Pago registrado (con Pedido actualizado)
    deactivate Svc
    Ctrl-->>UI: 201 Created / 200 OK (Pago JSON)
    UI->>UI: Actualizar tabla de pedidos, drawer, KPIs y pagos recientes
```

---

## 4. Cambios Propuestos por Componente

### Componente 1: Modelo de Dominio y Persistencia (Backend) [COMPLETADO]
- [x] Modificar [`Pedido.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pedido.java) para incorporar constantes de estado financiero, `saldoRestante`, `estadoFinanciero`, getters seguros e `isHabilitadoParaProduccion()`.
- [x] Modificar [`Pago.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pago.java) para incorporar `canalRecepcion`, `referenciaComprobante` y `comprobante`.
- [x] Crear DTO [`RegistrarPagoRequest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Dto/RegistrarPagoRequest.java).
- [x] Crear migración SQL `V2__fin01_pagos_y_saldos.sql`.

### Componente 2: Servicio de Negocio y Reglas ATDD (Backend) [COMPLETADO]
- [x] Crear `PagoService.java` con lógica transaccional, bloqueo pesimista y validación de reglas CA-02, CA-03, CA-04, RN-01 a RN-04.
- [x] Modificar `PagoController.java` para delegar en `PagoService` y soportar endpoints complementarios.
- [x] Adaptar `PedidoController.java`, `PedidoService.java` y `CheckoutService.java` para inicializar y mantener `saldoRestante` y `estadoFinanciero`.
- [x] Crear e integrar suites de pruebas unitarias y de integración `PagoServiceTest.java` y `PagoControllerTest.java`.

### Componente 3: Interfaz de Usuario en Panel de Gestión (Frontend) [COMPLETADO]
- [x] Actualizar `pagos.html` con campos obligatorios, resumen contable y selector de canal/referencia.
- [x] Actualizar `paneles-detalle.html` y `pedidos.js` para incluir botón "Registrar pago" y mostrar saldo/estado financiero.
- [x] Actualizar `pagos.js`, `clientes.js` y `admin.css`.

### Componente 4: Verificación y Documentación [COMPLETADO]
- [x] Crear pruebas automatizadas `PagoServiceTest.java` y `PagoControllerTest.java`.
- [x] Ejecutar suite completa `mvn test` (62 tests en verde).
- [x] Generar walkthrough final `docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md`.

---

## 5. Matriz de Trazabilidad ATDD (Criterios $\leftrightarrow$ Pruebas Automatizadas)

| ID | Regla / Escenario Gherkin | Componente que lo implementa | Test Automatizado |
| :--- | :--- | :--- | :--- |
| **CA-01** | Acceso desde detalle de pedido y desde módulo de caja | `paneles-detalle.html`, `pedidos.js`, `pagos.html`, `pagos.js` | `PagoControllerTest` + `ViewRenderingTest` |
| **CA-02** | Campos obligatorios (`Pedido asociado`, `Monto abonado`, `Tipo de pago`) | `PagoService.validarSolicitud()`, `pagos.js` | `PagoServiceTest.validaCamposObligatorios()` |
| **CA-03** | Descuento automático del `saldoRestante` del pedido | `PagoService.registrarPago()` | `PagoServiceTest.registraSenia50PorcientoEnEfectivo()` |
| **CA-04** | Transición automática a `"Pagado"` y `pagado = true` cuando `saldoRestante == 0` | `PagoService.registrarPago()` | `PagoServiceTest.cancelaSaldoRestantePorTransferencia()` |
| **RN-01** | Rechazo de seña inicial `< 50%` (`1000.00`, `2500.00`, `4999.99` sobre `10000.00`) | `PagoService.registrarPago()` | `PagoServiceTest.rechazaSeniaInicialMenorAl50Porciento()` (`@ParameterizedTest`) |
| **RN-02** | Rechazo de pago `> saldoRestante` (`10000.01`, `5000.50`, `8000.00`) | `PagoService.registrarPago()` | `PagoServiceTest.rechazaPagoQueExcedeSaldoRestante()` (`@ParameterizedTest`) |
| **RN-03** | Rechazo de monto `<= 0` (`0.00`, `-1.00`, `-5000.00`) | `PagoService.registrarPago()` | `PagoServiceTest.rechazaMontosMenoresOIgualesACero()` (`@ParameterizedTest`) |
| **RN-04** | Rechazo de `"Transferencia"` sin número de comprobante/referencia | `PagoService.registrarPago()` | `PagoServiceTest.rechazaTransferenciaSinComprobante()` |

---

## 6. Plan de Verificación

### 6.1. Pruebas Automatizadas (JUnit 5 + Mockito + MockMvc)
```powershell
.\mvnw.cmd test
```

### 6.2. Verificación Manual y Walkthrough
Documentar resultados en `docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md`.
