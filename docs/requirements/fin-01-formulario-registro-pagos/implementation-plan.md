# Plan de Implementación Técnica — [FIN-01] Formulario de Registro de Pagos

**Módulo:** Registro Manual de Pagos  
**Artefactos Vinculados:**  
- Requerimiento: [`docs/requirements/fin-01-formulario-registro-pagos/requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/requirement.md)  
- Especificación ATDD: [`docs/requirements/fin-01-formulario-registro-pagos/atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/atdd.md)  
- Walkthrough: [`docs/requirements/fin-01-formulario-registro-pagos/walkthrough.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/walkthrough.md)  
**Ciclo de Ingeniería:** ATDD + TDD Red -> Green -> Refactor (AAA Pattern)  

---

## 1. Análisis de Brecha (Gap Analysis) y Arquitectura

### 1.1. Estado Inicial vs. Estado Deseado

| Componente | Estado Inicial en el Código | Brecha Técnica a Resolver para `[FIN-01]` |
| :--- | :--- | :--- |
| **Entidad [`Pedido`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pedido.java)** | Solo contenía `monto`, `estado` (operativo) y `pagado` (`boolean`). | Incorporar `saldoRestante` (`Double`), `estadoFinanciero` (`"Pendiente de pago"`, `"Señado"`, `"Pagado"`) y método `isHabilitadoParaProduccion()`. |
| **Entidad [`Pago`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Model/Pago.java)** | Solo contenía `id`, `cliente`, `pedido`, `monto`, `metodo`, `fecha`. | Incorporar `canalRecepcion` (`"Taller"`, `"WhatsApp"`), `referenciaComprobante` (`String`, obligatorio en transferencias) y `comprobante` (`String` Base64 / URL). |
| **Repositorio [`PedidoRepository`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Repository/PedidoRepository.java)** | Solo contaba con métodos CRUD estándar `findById`. | Incorporar query con bloqueo pesimista: `@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("SELECT p FROM Pedido p WHERE p.id = :id") Optional<Pedido> findByIdForUpdate(@Param("id") Integer id)`. |
| **Capa de Servicios [`PagoService`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Service/PagoService.java)** | El controlador persistía directamente sin servicio transaccional ni validación de reglas de negocio. | Crear `PagoService` transaccional con validaciones de **RN-01** (seña 50%), **RN-02** (saldo restante), **RN-03** (monto > 0), **RN-04** (comprobante en transferencia) y **RN-05** (reversión de saldo al eliminar). |
| **Panel de Gestión UI / Frontend** | `pagos.html` obligaba a buscar por cliente sin mostrar saldo ni comprobante; `paneles-detalle.html` no permitía registrar cobros. | Formulario rápido en `pagos.html` con tarjeta de balance, botones rápidos (50% y saldo total), validación dinámica de comprobante y botón "Registrar pago" directo desde el drawer de pedidos. |

---

## 2. Diagramas de Arquitectura

### 2.1. Máquina de Estados Financieros del Pedido

```mermaid
stateDiagram-v2
    [*] --> PendienteDePago : Pedido creado (pagado = false, saldoRestante = monto)
    [*] --> Pagado : Pedido creado ya pagado (pagado = true, saldoRestante = 0.00)

    state "Pendiente de pago" as PendienteDePago
    state "Señado" as Seniado
    state "Pagado" as Pagado

    PendienteDePago --> Seniado : Pago inicial >= 50% y < 100% del total\n[Habilitado para Producción]
    PendienteDePago --> Pagado : Pago inicial == 100% del total\n[saldoRestante = 0.00, pagado = true]
    Seniado --> Seniado : Pago parcial adicional (0 < pago < saldoRestante)
    Seniado --> Pagado : Pago restante == saldoRestante\n[saldoRestante = 0.00, pagado = true]
    Pagado --> Seniado : Se elimina un pago y saldoRestante > 0.00\n[pagado = false]
    Seniado --> PendienteDePago : Se eliminan todos los pagos\n[saldoRestante == monto]
```

### 2.2. Flujo de Secuencia Transaccional (`POST /api/pagos`)

```mermaid
sequenceDiagram
    autonumber
    actor Cajero as Cajero / Admin
    participant UI as Panel Frontend (pagos.js / pedidos.js)
    participant Ctrl as PagoController
    participant Svc as PagoService
    participant PedRepo as PedidoRepository
    participant PagoRepo as PagoRepository

    Cajero->>UI: Completa formulario de cobro (o botón rápido seña/saldo)
    UI->>Ctrl: POST /api/pagos (RegistrarPagoRequest JSON)
    activate Ctrl
    Ctrl->>Svc: registrarPago(request)
    activate Svc
    Svc->>Svc: Validar CA-02, RN-03, RN-04 (campos, monto > 0, referencia si transf.)
    Svc->>PedRepo: findByIdForUpdate(pedidoId) [PESSIMISTIC_WRITE]
    PedRepo-->>Svc: Pedido con bloqueo exclusivo
    Svc->>Svc: Validar RN-02 (monto <= saldoRestante)
    Svc->>Svc: Si es primer pago, validar RN-01 (monto >= 50% de total)
    Svc->>PagoRepo: save(Pago)
    Svc->>Svc: Actualizar saldoRestante y transición de estadoFinanciero
    Svc->>PedRepo: save(Pedido)
    Svc-->>Ctrl: Pago persistido con Pedido sincronizado
    deactivate Svc
    Ctrl-->>UI: 200 OK / 201 Created (Pago JSON)
    deactivate Ctrl
    UI->>UI: Refrescar balance contable, tabla de pedidos y drawer
```

---

## 3. Plan de Fases TDD (Red -> Green -> Refactor)

### Fase 1: Especificación ATDD y Definición de Contratos (Hecho)
- Inspeccionar la tarjeta Trello `[FIN-01]`, definir criterios de aceptación y reglas derivadas.
- Formalizar los escenarios Gherkin en `docs/requirements/fin-01-formulario-registro-pagos/atdd.md`.
- Definir el DTO `RegistrarPagoRequest` y el contrato de `PagoService`.

### Fase 2: TDD Fase Roja (Tests Primero bajo Patrón AAA)
- Escribir `PagoServiceTest` con los métodos de prueba unitarios antes de la implementación:
  1. `shouldRegisterFiftyPercentDeposit_whenCashInWorkshop()`: Happy path de seña del 50%.
  2. `shouldPayFullBalance_whenTransferViaWhatsAppWithReference()`: Happy path de cancelación de saldo total.
  3. `shouldRejectDeposit_whenAmountIsLessThanFiftyPercent()`: Test parametrizado para **RN-01**.
  4. `shouldRejectPayment_whenAmountExceedsRemainingBalance()`: Test parametrizado para **RN-02**.
  5. `shouldRejectPayment_whenAmountIsZeroOrNegative()`: Test parametrizado para **RN-03**.
  6. `shouldRejectTransferPayment_whenReferenceIsBlank()`: Validación de **RN-04**.
  7. `shouldThrowBadRequest_whenMandatoryFieldsMissing()`: Validación de **CA-02**.
  8. `shouldRevertBalanceAndStatus_whenPaymentIsDeleted()`: Regla de reversión **RN-05**.
- Escribir `PagoControllerTest` (WebMvcTest) para verificar códigos de estado HTTP (200, 400, 404) y serialización JSON.
- **Evidencia requerida:** Ejecutar `mvn test -Dtest=PagoServiceTest` y verificar fallo inicial (**RED Phase**).

### Fase 3: TDD Fase Verde (Implementación Mínima Viable)
- **Modelo de Dominio:**
  - Agregar campos en `Pedido.java`: `saldoRestante`, `estadoFinanciero` y `isHabilitadoParaProduccion()`.
  - Agregar campos en `Pago.java`: `canalRecepcion`, `referenciaComprobante`, `comprobante`.
- **Persistencia:**
  - Agregar método `findByIdForUpdate(Integer id)` en `PedidoRepository`.
  - Crear script SQL de soporte idempotente `V2__fin01_pagos_y_saldos.sql`.
- **Lógica de Servicio:**
  - Implementar `PagoService.registrarPago()` con todas las aserciones de negocio y actualización de saldo.
  - Implementar `PagoService.eliminarPago()` con recálculo dinámico de saldo y reversión de estados.
- **Controlador REST:**
  - Exponer `POST /api/pagos` y `DELETE /api/pagos/{id}` en `PagoController`.
- **Evidencia requerida:** Re-ejecutar `mvn test -Dtest=PagoServiceTest,PagoControllerTest` y confirmar que todos los tests pasan (**GREEN Phase**).

### Fase 4: Integración UI / Frontend
- Actualizar `pagos.html` con selectores de pedido directo, tarjeta de resumen dinámico (Total, Pagado, Saldo pendiente, Seña mínima), selector de canal (`Taller` / `WhatsApp`), selector de método (`Efectivo` / `Transferencia`) y validación dinámica de comprobante.
- Conectar botones directos en `pagos.js` para autofill del 50% de seña o 100% del saldo.
- En `pedidos.js`, vincular el botón `#pedidoRegistrarPago` en el drawer de detalle del pedido para navegar a caja precargando el pedido seleccionado (**CA-01**).
- Agregar columna "Saldo Pendiente" en la grilla de pedidos (`pedidos.html` / `pedidos.js`).

### Fase 5: TDD Refactor y Pruebas de Regresión
- Limpiar duplicaciones de redondeo contable en `PagoService`.
- Asegurar nombres expresivos y cohesión alta.
- Ejecutar la suite completa de pruebas: `mvn test` para validar 100% en **GREEN** sin efectos secundarios ni regresiones.

---

## 4. STOP GATE: Control de Aprobación

> [!IMPORTANT]
> **STOP GATE ACTIVO:**  
> Ningún archivo de código de producción (`src/main/**`) debe modificarse sin la previa revisión y confirmación por parte del usuario de este plan y de las especificaciones en `docs/requirements/fin-01-formulario-registro-pagos/`.
