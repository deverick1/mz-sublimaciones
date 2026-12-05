# Documentación del Proyecto — MZ Sublimaciones

---

## 1. A/DOO (Análisis y Diseño Orientado a Objetos)

### 1.1. Descripción del Problema y Objetivo del Sistema
**MZ Sublimaciones** es un sistema para gestionar la venta y producción de artículos personalizados (remeras sublimadas, remeras en DTF y tazas), prendas lisas y packs de diseños digitales descargables.

El objetivo del sistema es centralizar:
* La **venta online y presencial (mostrador)** con cálculo automático de precios y descuentos por cantidad.
* La **personalización de productos** adjuntando los diseños del cliente y su ubicación en la prenda.
* El **cobro de señas (50%) o pagos totales (100%)** y el control del saldo pendiente antes de entregar.
* El **seguimiento del trabajo en el taller** (desde que se confirma el pedido hasta que se produce y se entrega) y el **control de stock de insumos**.

### 1.2. Actores del Sistema
* **Cliente:** Navega el catálogo, personaliza productos, realiza pedidos abonando seña o total, consulta el estado de sus compras y descarga los packs digitales adquiridos.
* **Empleado (Operador de Taller / Mostrador):** Atiende ventas presenciales, cobra saldos pendientes en caja, consulta la cola de trabajo del taller, descarga los diseños de los clientes para estampar y actualiza el estado de los pedidos.
* **Administrador:** Gestiona el catálogo de productos, insumos base, tarifas de estampado, packs digitales y consulta los reportes de ventas, costos y ganancias.
* **Pasarela de Pago (Mercado Pago):** Sistema externo encargado de procesar los pagos online y confirmar su acreditación.

### 1.3. Organización del Diseño (División de Responsabilidades)
Bajo el enfoque orientado a objetos, el sistema divide sus responsabilidades en tres bloques claros:
1. **Objetos de Negocio (Dominio):** Representan las entidades reales del taller y la tienda (`Pedido`, `DetallePedido`, `Producto`, `InsumoBase`, `TarifaEstampado`, `Cliente`, `Pago`).
2. **Coordinadores de Casos de Uso (Servicios):** Aplican las reglas comerciales (calcular precios por tramo, acreditar pagos, descontar o reintegrar stock y validar cambios de estado en el taller).
3. **Interfaces con el Exterior (Controladores y Adaptadores):** Reciben las acciones del usuario desde la web y se comunican con servicios externos (pasarela de pagos, almacenamiento de archivos y envío de correos).

---

## 2. Modelo de Dominio

El Modelo de Dominio representa los conceptos reales del negocio y cómo se relacionan entre sí, independientemente de la base de datos o la tecnología.

```mermaid
classDiagram
    direction TB

    class Usuario {
        email
        nombre
        rol
        activo
    }

    class Cliente {
        nombre
        apellido
        telefono
        email
        direccion
        fechaAlta
    }

    class Producto {
        nombre
        descripcion
        tipoProducto
        categoria
        tecnicaDefault
        precioFijo
        activo
    }

    class InsumoBase {
        nombre
        categoria
        talle
        color
        stockActual
        stockMinimo
        costoUnitario
        esConsumible
    }

    class TarifaEstampado {
        tecnica
        nombreEstampa
        medidaCm
        costoInsumoTotal
        precioTramo1
        precioTramo2
        precioTramo3
    }

    class Pedido {
        codigo
        canal
        estado
        formaEntrega
        total
        costoTotal
        gananciaEstimada
        montoPagado
        saldoPendiente
        requiereReposicion
        fechaCreacion
    }

    class PedidoItem {
        cantidad
        talle
        color
        tecnicaAplicada
        precioUnitarioAplicado
        costoUnitarioAplicado
        subtotal
        descargaHabilitada
    }

    class DetallePedidoArchivo {
        cara
        nombreOriginal
        posXPct
        posYPct
        anguloGrados
        anchoCm
        altoCm
    }

    class Pago {
        fecha
        monto
        metodoPago
        tipoPago
    }

    class MovimientoStock {
        tipoMovimiento
        cantidadDelta
        stockResultante
        motivo
        fecha
    }

    Usuario "0..1" -- "1" Cliente : posee cuenta
    Cliente "1" -- "0..*" Pedido : realiza
    Pedido "1" *-- "1..*" PedidoItem : compuesto por
    PedidoItem "1" *-- "0..2" DetallePedidoArchivo : incluye diseño
    Pedido "1" -- "0..*" Pago : se abona con
    Producto "1" -- "0..*" PedidoItem : se vende en
    InsumoBase "0..1" -- "0..*" Producto : materia prima de
    TarifaEstampado "0..1" -- "0..*" PedidoItem : define tarifa de
    InsumoBase "1" -- "0..*" MovimientoStock : registra cambios en
```

### Reglas Principales del Dominio
* **Precios por Tramos en Sublimación:** Las prendas textiles sublimadas bajan su precio unitario según la cantidad total de prendas de sublimación en el pedido: **Tramo 1** (1 a 4 u.), **Tramo 2** (5 a 9 u.) y **Tramo 3** (10 o más u.).
* **Seña del 50% o Pago Total 100%:** Todo pedido puede confirmarse abonando el 50% de seña o el 100% del total.
* **Condición de Entrega o Descarga:** Ningún pedido físico puede entregarse ni ningún pack digital puede descargarse mientras exista saldo pendiente (`saldoPendiente > 0`).
* **Política "A Producir":** Si no alcanza el stock físico de un insumo al confirmar un pago, la venta no se bloquea; el stock se descuenta igual (quedando negativo) y el pedido se marca con `requiereReposicion = true` para alertar al taller y al administrador.

---

## 3. Use Cases y User Stories

### 3.1. Diagrama de Casos de Uso

```mermaid
flowchart LR
    Cli(["Cliente"])
    Emp(["Empleado"])
    Adm(["Administrador"])

    subgraph Sistema["Sistema MZ Sublimaciones"]
        CU01(["CU-01: Personalizar Producto y Cotizar Carrito"])
        CU02(["CU-02: Realizar Pedido Online (Seña 50% o Total)"])
        CU03(["CU-03: Descargar Pack Digital Comprado"])
        CU04(["CU-04: Registrar Pedido Presencial en Mostrador"])
        CU05(["CU-05: Cobrar Saldo Pendiente"])
        CU06(["CU-06: Gestionar Producción y Entrega en Taller"])
        CU07(["CU-07: Administrar Catálogo, Tarifas y Stock"])
        CU08(["CU-08: Consultar Reportes y Ganancias"])
    end

    Cli --> CU01
    Cli --> CU02
    Cli --> CU03
    Cli --> CU05

    Emp --> CU04
    Emp --> CU05
    Emp --> CU06

    Adm --> CU04
    Adm --> CU05
    Adm --> CU06
    Adm --> CU07
    Adm --> CU08
```

### 3.2. User Stories y Especificación de Casos de Uso

#### CU-01: Personalizar Producto y Cotizar Carrito
* **User Story:** *Como cliente, quiero elegir una prenda, subir mi diseño ubicándolo en el tamaño de estampa elegido y ver cómo se calcula el precio del carrito según la cantidad de prendas, para conocer el total y los descuentos antes de comprar.*
* **Actor:** Cliente.
* **Flujo Principal:**
  1. El cliente selecciona un producto del catálogo, elige talle, color y tamaño de estampa.
  2. Si el producto es personalizado, sube su archivo de diseño (frente y/o espalda) y define su posición y rotación dentro del área de impresión.
  3. El cliente agrega el producto al carrito.
  4. El sistema suma las prendas de sublimación para determinar el tramo de precio aplicable (1-4, 5-9 o 10+ unidades) y muestra el subtotal, el total y el valor de la seña del 50%.

#### CU-02: Realizar Pedido Online (Seña 50% o Total 100%)
* **User Story:** *Como cliente, quiero confirmar mi carrito eligiendo forma de entrega y si abonar el 50% de seña o el 100% del total mediante Mercado Pago, para dejar mi pedido registrado.*
* **Actor:** Cliente.
* **Flujo Principal:**
  1. El cliente inicia el checkout, elige la forma de entrega (retiro en local, envío a domicilio o digital) y selecciona pagar Seña (50%) o Total (100%).
  2. El sistema registra el pedido como pendiente de pago y redirige al cliente a la pasarela de Mercado Pago.
  3. Una vez aprobado el pago, el sistema registra el cobro, descuenta el stock de los insumos físicos y pasa el pedido a estado `CONFIRMADO` (para entrar al taller) o `PAGADO_DISPONIBLE` (si es un pack digital pagado al 100%).
* **Flujo Alternativo:**
  * *3a. Stock insuficiente:* El sistema permite la compra, deja el stock en negativo y marca el pedido como `"A Producir"` (`requiereReposicion`) para que el administrador reponga el insumo.

#### CU-03: Descargar Pack Digital Comprado
* **User Story:** *Como cliente, quiero descargar los packs de diseños digitales que compré desde mi perfil una vez abonado el 100% del pedido.*
* **Actor:** Cliente.
* **Flujo Principal:**
  1. El cliente ingresa a la sección `"Mis Descargas"`.
  2. Selecciona el pack digital adquirido.
  3. El sistema verifica que el pedido pertenezca a ese cliente y que el saldo pendiente sea `$0`.
  4. El sistema inicia la descarga del archivo y registra la cantidad de descargas realizadas.
* **Flujo Alternativo:**
  * *3a. Pedido señado al 50%:* El sistema informa que debe abonar el 50% restante antes de habilitar la descarga.

#### CU-04: Registrar Pedido Presencial en Mostrador
* **User Story:** *Como empleado o administrador, quiero cargar un pedido en el mostrador para un cliente que viene al local y registrar su pago inicial (mínimo 50%) en efectivo o Mercado Pago, para enviarlo directamente a producción.*
* **Actor:** Empleado / Administrador.
* **Flujo Principal:**
  1. El operador selecciona un cliente existente o carga los datos de uno nuevo.
  2. Agrega los productos solicitados; el sistema calcula el total con las mismas reglas de precios de la tienda.
  3. El operador ingresa el monto abonado ($\ge 50\%$) y el método de pago (Efectivo o Mercado Pago).
  4. El sistema crea el pedido en estado `CONFIRMADO`, registra el pago y descuenta el stock de insumos.

#### CU-05: Cobrar Saldo Pendiente
* **User Story:** *Como empleado o administrador (o cliente desde la web), quiero registrar el pago del saldo restante de un pedido señado, para cancelar la deuda y habilitar su entrega o descarga.*
* **Actor:** Empleado / Administrador / Cliente.
* **Flujo Principal:**
  1. El actor selecciona un pedido con saldo pendiente mayor a cero.
  2. Registra el pago del saldo restante (en caja local o vía Mercado Pago).
  3. El sistema actualiza el monto pagado al 100%, deja el saldo pendiente en `$0` y habilita el pedido para ser entregado o descargado.

#### CU-06: Gestionar Producción y Entrega en Taller
* **User Story:** *Como empleado de taller, quiero ver la lista de pedidos confirmados, descargar los diseños del cliente con sus medidas de estampado y actualizar el estado del pedido a medida que avanza hasta entregárselo al cliente.*
* **Actor:** Empleado / Administrador.
* **Flujo Principal:**
  1. El operador consulta la cola del taller, viendo destacados los pedidos que requieren reposición de stock.
  2. Abre el detalle del pedido y descarga los archivos de diseño junto con su guía de posición y tamaño.
  3. Al comenzar a trabajar, cambia el estado de `CONFIRMADO` a `EN_PRODUCCION`.
  4. Al finalizar el estampado, cambia el estado a `TERMINADO` (el sistema envía un correo automático avisando al cliente).
  5. Cuando el cliente retira el producto, cambia el estado a `ENTREGADO`.
* **Flujos Alternativos:**
  * *5a. Saldo pendiente sin pagar:* Si `saldoPendiente > 0`, el sistema impide pasar a `ENTREGADO` hasta que se cobre el saldo en caja.
  * *5b. Cancelación del pedido:* Si el pedido se cancela estando `CONFIRMADO` o `EN_PRODUCCION`, el sistema devuelve automáticamente las unidades al stock del insumo base.

#### CU-07: Administrar Catálogo, Tarifas y Stock
* **User Story:** *Como administrador, quiero gestionar los productos, las tarifas de estampado (Sublimación y DTF) y el inventario de insumos base, para mantener actualizada la oferta y el stock del taller.*
* **Actor:** Administrador (y Empleado solo para registrar baja de consumibles).
* **Flujo Principal:**
  1. El administrador da de alta o actualiza productos, packs digitales, tarifas de estampado e insumos base (registrando reposiciones de stock).
  2. Cuando en el taller se termina un consumible (resma de papel, tinta, rollo DTF), el empleado o administrador registra su baja manual y el sistema avisa si el stock queda por debajo del mínimo.

#### CU-08: Consultar Reportes, Ganancias y Calculadora de Costos
* **User Story:** *Como administrador, quiero ver los ingresos, costos, ganancia neta y alertas de stock, además de contar con una calculadora de costos para simular precios y armar presupuestos rápidos.*
* **Actor:** Administrador.
* **Flujo Principal:**
  1. El administrador consulta el dashboard financiero donde visualiza ventas totales, costos de insumos, ganancia neta (`total - costoTotal`) y alertas de insumos con stock bajo o negativo.
  2. Utiliza la calculadora de costos para simular variaciones en insumos (metro DTF, hoja A4, bajada de plancha) y generar presupuestos rápidos para clientes.

---

## 4. Diagramas de Interacción

### 4.1. Diagrama de Secuencia: Realizar Pedido Online y Acreditar Pago (CU-01 y CU-02)

```mermaid
sequenceDiagram
    autonumber
    actor Cliente
    participant Tienda as Controlador Checkout
    participant MotorPrecios as PricingEngineService
    participant GestorCheckout as CheckoutProService
    participant MP as Mercado Pago
    participant GestorPagos as MercadoPagoWebhookService

    Cliente->>Tienda: Confirmar carrito (ítems, entrega, Seña 50% o Total 100%)
    Tienda->>GestorCheckout: iniciarCheckoutWeb(datosPedido)
    GestorCheckout->>MotorPrecios: cotizarInterno(items)
    MotorPrecios-->>GestorCheckout: Total, CostoTotal, Ganancia y Monto a Cobrar
    GestorCheckout->>GestorCheckout: Guarda Pedido (PENDIENTE_SENA) y Archivos de Diseño
    GestorCheckout->>MP: crearPreferencia(codigoPedido, montoACobrar)
    MP-->>GestorCheckout: URL de pago (initPoint)
    GestorCheckout-->>Cliente: Redirige a Mercado Pago

    Cliente->>MP: Realiza el pago
    MP->>GestorPagos: Notificación Webhook (pago aprobado)
    GestorPagos->>GestorPagos: Registra Pago y actualiza saldo del Pedido
    GestorPagos->>GestorPagos: Descuenta stock de InsumoBase (marca "A Producir" si stock < 0)
    GestorPagos->>GestorPagos: Cambia estado del Pedido a CONFIRMADO
    GestorPagos-->>Cliente: Envía email de confirmación de pago
```

### 4.2. Diagrama de Secuencia: Producción en Taller, Cobro de Saldo y Entrega (CU-05 y CU-06)

```mermaid
sequenceDiagram
    autonumber
    actor Empleado
    participant Taller as TallerPedidoService
    participant Caja as CajaSaldoService
    participant Pedido as Pedido / InsumoBase

    Empleado->>Taller: avanzarEstado(pedidoId, EN_PRODUCCION)
    Taller->>Pedido: Actualiza estado a EN_PRODUCCION y fecha de inicio
    Taller-->>Empleado: Pedido en producción

    Empleado->>Taller: avanzarEstado(pedidoId, TERMINADO)
    Taller->>Pedido: Actualiza estado a TERMINADO
    Taller-->>Empleado: Pedido terminado (envía aviso por email al cliente)

    alt El pedido tiene saldoPendiente > 0 (fue abonado con Seña 50%)
        Empleado->>Taller: avanzarEstado(pedidoId, ENTREGADO)
        Taller-->>Empleado: Rechaza entrega (existe saldo pendiente)
        Empleado->>Caja: registrarCobroSaldo(pedidoId, montoRestante, metodoPago)
        Caja->>Pedido: Registra Pago, deja saldoPendiente = 0 y pagado = true
        Caja-->>Empleado: Saldo cancelado (entrega habilitada)
    end

    Empleado->>Taller: avanzarEstado(pedidoId, ENTREGADO)
    Taller->>Pedido: Verifica saldoPendiente == 0 y actualiza estado a ENTREGADO
    Taller-->>Empleado: Pedido entregado con éxito
```

### 4.3. Diagrama de Secuencia: Descarga de Pack Digital (CU-03)

```mermaid
sequenceDiagram
    autonumber
    actor Cliente
    participant Controlador as ClientePackDescargaController
    participant Servicio as PackDigitalDescargaService
    participant Storage as ObjectStorageService

    Cliente->>Controlador: Solicita descargar pack digital (detalleId)
    Controlador->>Servicio: prepararDescargaSegura(detalleId, usuario)
    Servicio->>Servicio: Verifica que el pedido pertenezca al Cliente
    alt Pedido con saldo pendiente (Señado 50%)
        Servicio-->>Cliente: Informa que debe saldar el 100% para descargar
    else Pedido pagado al 100% (saldoPendiente == 0)
        Servicio->>Storage: openStream(archivoDigitalKey)
        Storage-->>Servicio: Stream del archivo (.rar / .zip / .pdf)
        Servicio->>Servicio: Incrementa contador de descargas realizadas
        Servicio-->>Cliente: Descarga del archivo digital
    end
```

---

## 5. Diagramas de Clase

### 5.1. Diagrama de Clases del Dominio Principal

```mermaid
classDiagram
    direction TB

    class Usuario {
        -Long id
        -String nombre
        -String email
        -String password
        -Rol rol
        -boolean activo
    }

    class Cliente {
        -int id
        -String nombre
        -String apellido
        -String telefono
        -String direccion
        -String email
        -LocalDate fechaAlta
    }

    class Producto {
        -int id
        -String nombre
        -String descripcion
        -TipoProducto tipo
        -CategoriaProducto categoriaComercial
        -TecnicaEstampado tecnicaDefault
        -BigDecimal precioFijo
        -BigDecimal costoFijo
        -String archivoDigitalKey
        -String imagenPortadaUrl
        -boolean activo
        +getTallesDisponibles() List~String~
        +getPrecioEfectivo(int cantidad) double
    }

    class InsumoBase {
        -Long id
        -String nombre
        -CategoriaInsumo categoria
        -String talle
        -String color
        -int stockActual
        -int stockMinimo
        -BigDecimal costoUnitario
        -boolean esConsumible
        -boolean activo
    }

    class TarifaEstampado {
        -Long id
        -TecnicaEstampado tecnica
        -String nombreEstampa
        -String medidaCm
        -Integer entranPorMetro
        -BigDecimal costoInsumoTotal
        -BigDecimal precioTramo1
        -BigDecimal precioTramo2
        -BigDecimal precioTramo3
        -boolean activo
    }

    class Pedido {
        -int id
        -String codigo
        -CanalPedido canal
        -EstadoPedidoV3 estadoV3
        -BigDecimal totalDecimal
        -BigDecimal costoTotal
        -BigDecimal gananciaEstimada
        -BigDecimal montoPagado
        -BigDecimal saldoPendiente
        -boolean pagado
        -boolean requiereReposicion
        -boolean stockDescontado
        -String formaEntrega
        -LocalDateTime fechaCreacion
        +getSaldoRestante() double
        +getEstadoFinanciero() String
        +isHabilitadoParaProduccion() boolean
    }

    class PedidoItem {
        -int id
        -int productoId
        -String nombreProducto
        -int cantidad
        -TecnicaEstampado tecnicaAplicada
        -String talle
        -String color
        -BigDecimal precioUnitarioAplicado
        -BigDecimal costoUnitarioAplicado
        -BigDecimal subtotalDecimal
        -boolean descargaHabilitada
        -int descargasRealizadas
    }

    class DetallePedidoArchivo {
        -Long id
        -CaraDiseno cara
        -String storageKey
        -String nombreOriginal
        -BigDecimal posXPct
        -BigDecimal posYPct
        -BigDecimal anguloGrados
        -BigDecimal anchoCm
        -BigDecimal altoCm
        -Integer dpiCalculado
    }

    class Pago {
        -int id
        -BigDecimal montoDecimal
        -String metodo
        -TipoPago tipoPago
        -String mpPaymentId
        -Long registradoPorId
        -LocalDateTime fechaHora
    }

    class MovimientoStock {
        -Long id
        -TipoMovimientoStock tipo
        -int cantidadDelta
        -int stockResultante
        -Integer pedidoId
        -String motivo
        -LocalDateTime fecha
    }

    Cliente "1" --> "0..1" Usuario
    Pedido "0..*" --> "1" Cliente
    Pedido "1" *-- "1..*" PedidoItem
    PedidoItem "1" *-- "0..2" DetallePedidoArchivo
    Pago "0..*" --> "1" Pedido
    Producto "0..*" --> "0..1" InsumoBase
    PedidoItem "0..*" ..> "1" Producto
    PedidoItem "0..*" ..> "0..1" TarifaEstampado
    PedidoItem "0..*" ..> "0..1" InsumoBase
    MovimientoStock "0..*" --> "1" InsumoBase
```

### 5.2. Diagrama de Clases de Servicios Principales

```mermaid
classDiagram
    direction TB

    class PricingEngineService {
        +cotizarPublico(CotizacionCarritoRequest) CotizacionCarritoPublicaResponse
        +cotizarInterno(CotizacionCarritoRequest) CotizacionCarritoInterna
    }

    class CheckoutProService {
        +iniciarCheckoutWeb(CheckoutProRequest, String email) CheckoutProResponse
        +generarPreferenciaSaldoRestante(Integer pedidoId, String email) SaldoPreferenciaResponse
    }

    class MercadoPagoWebhookService {
        +procesarNotificacionPago(MpPagoDetalle) void
    }

    class PedidoPresencialService {
        +registrarPedidoPresencial(PedidoPresencialRequest, String email) PedidoOperativoResponse
    }

    class CajaSaldoService {
        +registrarCobroSaldo(CobrarSaldoCajaRequest, String email) CobroSaldoResponse
        +obtenerResumenCajaPedido(Integer pedidoId) ResumenCajaPedidoResponse
    }

    class TallerPedidoService {
        +listarColaTaller(EstadoPedidoV3, Boolean, CanalPedido) List~TallerPedidoResumenDto~
        +obtenerDetalleTaller(Integer pedidoId, String email) TallerPedidoDetalleResponse
        +avanzarEstado(Integer pedidoId, CambiarEstadoTallerRequest, String email) TallerPedidoDetalleResponse
        +cancelarPedido(Integer pedidoId, CancelarPedidoTallerRequest, String email) TallerPedidoDetalleResponse
    }

    class PackDigitalDescargaService {
        +listarDescargasCliente(String email) List~ClienteDescargaDto~
        +prepararDescargaSegura(Integer detalleId, String email) DescargaPackPreparada
    }

    class DashboardFinancieroService {
        +obtenerDashboardResumen(LocalDate desde, LocalDate hasta) DashboardAdminResponse
        +obtenerCentroAlertasStock() CentroAlertasStockDto
    }

    CheckoutProService --> PricingEngineService : cotiza carrito
    PedidoPresencialService --> PricingEngineService : cotiza mostrador
```

---

## 6. Glosario (Diccionario de Datos)

A continuación se detalla el **Diccionario de Datos** completo del sistema, especificando para cada entidad del dominio sus atributos, tipo de dato, restricciones (`PK`: Clave Primaria, `FK`: Clave Foránea, `UK`: Único, `NN`: Obligatorio / No Nulo) y descripción funcional, seguido por el diccionario de tipos enumerados.

---

### 6.1. Entidad: `Usuario` (Tabla `usuarios`)
Representa las credenciales y permisos de acceso al sistema tanto para el personal interno como para los clientes registrados.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único del usuario. |
| `email` | `String` / `VARCHAR(255)` | `UK`, `NN` | Correo electrónico utilizado como nombre de usuario para iniciar sesión. |
| `password` | `String` / `VARCHAR(255)` | `NN` | Contraseña cifrada del usuario (hash BCrypt). |
| `nombre` | `String` / `VARCHAR(150)` | Opcional | Nombre visible del usuario u operador. |
| `telefono` | `String` / `VARCHAR(30)` | Opcional | Teléfono de contacto del usuario. |
| `rol` | `Enum (Rol)` / `VARCHAR(30)` | `NN` | Nivel de permisos asignado (`ADMIN`, `EMPLEADO`, `CLIENTE`). |
| `activo` | ` boolean` / `BOOLEAN` | `NN` (Default: `true`) | Indica si la cuenta está habilitada para operar en el sistema. |

---

### 6.2. Entidad: `Cliente` (Tabla `clientes`)
Representa a la persona física o comercio que realiza compras, ya sea desde la tienda web (vinculado a un `Usuario`) o en el mostrador presencial.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `int` / `INT` | `PK`, `NN`, Autoincremental | Identificador único del cliente. |
| `usuario_id` | `Long` / `BIGINT` | `FK (Usuario)`, `UK`, Opcional | Cuenta de usuario asociada (nulo si fue dado de alta en mostrador sin cuenta web). |
| `nombre` | `String` / `VARCHAR(120)` | `NN` | Nombre del cliente. |
| `apellido` | `String` / `VARCHAR(120)` | Opcional | Apellido del cliente. |
| `telefono` | `String` / `VARCHAR(50)` | Opcional | Número telefónico o WhatsApp de contacto. |
| `email` | `String` / `VARCHAR(255)` | Opcional | Correo electrónico para envío de comprobantes y avisos de retiro. |
| `direccion` | `String` / `VARCHAR(255)` | Opcional | Domicilio del cliente para envíos. |
| `fechaAlta` | `LocalDate` / `DATE` | `NN` | Fecha en la que el cliente fue registrado por primera vez. |

---

### 6.3. Entidad: `InsumoBase` (Tabla `insumos_base`)
Representa la materia prima física del taller (remeras lisas por talle/color, tazas blancas) y los consumibles internos (papel, tinta, film DTF). Es la única fuente de verdad del stock físico.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único del insumo base. |
| `nombre` | `String` / `VARCHAR(150)` | `NN` | Denominación descriptiva del insumo (ej. *"Remera Spum Blanca Talle M"*). |
| `categoria` | `Enum (CategoriaInsumo)` / `VARCHAR(40)` | `NN` | Clasificación técnica (`TEXTIL_SUBLIMACION`, `TEXTIL_DTF`, `TAZA`, `CONSUMIBLE`). |
| `talle` | `String` / `VARCHAR(30)` | Opcional | Talle de la prenda (`S`, `M`, `L`, `XL`, `XXL`); nulo en tazas o consumibles. |
| `color` | `String` / `VARCHAR(60)` | Opcional | Color del insumo base (ej. `Blanco`, `Negro`, `Gris Melange`). |
| `stockActual` | `int` / `INT` | `NN` (Default: `0`) | Cantidad física disponible. Admite valores negativos bajo la modalidad *"A Producir"*. |
| `stockMinimo` | `int` / `INT` | `NN` (Default: `0`) | Umbral de seguridad; si `stockActual <= stockMinimo` se dispara una alerta de reposición. |
| `costoUnitario` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($\ge 0.00$) | Costo de reposición o compra de una unidad del insumo base. |
| `esConsumible` | `boolean` / `BOOLEAN` | `NN` (Default: `false`) | `true` si es material interno de taller (resma, tinta, rollo); `false` si es prenda/taza vendible. |
| `activo` | `boolean` / `BOOLEAN` | `NN` (Default: `true`) | Baja lógica del insumo. |

---

### 6.4. Entidad: `MovimientoStock` (Tabla `movimientos_stock`)
Registro histórico e inmutable (auditoría) de cada entrada o salida de inventario sobre un `InsumoBase`.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único del movimiento de stock. |
| `insumo_base_id` | `Long` / `BIGINT` | `FK (InsumoBase)`, `NN` | Insumo físico afectado por el movimiento. |
| `tipo` | `Enum (TipoMovimientoStock)` / `VARCHAR(30)` | `NN` | Causa del movimiento (`VENTA`, `CANCELACION`, `REPOSICION`, `BAJA_CONSUMIBLE`, `AJUSTE`). |
| `cantidadDelta` | `int` / `INT` | `NN` ($\ne 0$) | Variación aplicada: negativo para egresos (`-3`) y positivo para ingresos/reintegros (`+3`). |
| `stockResultante` | `int` / `INT` | `NN` | Saldo de `stockActual` del insumo inmediatamente después de aplicar el movimiento. |
| `pedidoId` | `Integer` / `INT` | `FK (Pedido)`, Opcional | Pedido que originó el descuento por venta o el reintegro por cancelación. |
| `motivo` | `String` / `VARCHAR(500)` | `NN` | Descripción o justificación del movimiento (ej. *"Venta Checkout Pro MZ-2026-..."*). |
| `usuario_id` | `Long` / `BIGINT` | `FK (Usuario)`, Opcional | Operador que ejecutó la acción manual (reposición, baja de consumible o cancelación). |
| `fecha` | `LocalDateTime` / `DATETIME` | `NN` | Fecha y hora exacta del movimiento. |

---

### 6.5. Entidad: `TarifaEstampado` (Tabla `tarifas_estampado`)
Define la matriz oficial de costos y precios de venta según la técnica de estampado (`SUBLIMACION` o `DTF`) y las dimensiones de la estampa.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único de la tarifa. |
| `tecnica` | `Enum (TecnicaEstampado)` / `VARCHAR(30)` | `NN`, `UK(tecnica, nombre_estampa)` | Técnica aplicada (`SUBLIMACION` o `DTF`). |
| `nombreEstampa` | `String` / `VARCHAR(120)` | `NN`, `UK(tecnica, nombre_estampa)` | Nombre comercial del tamaño (ej. *"Logo bolsillo"*, *"Hoja A4 completa"*, *"Frente + espalda"*). |
| `medidaCm` | `String` / `VARCHAR(60)` | `NN` | Dimensiones físicas en centímetros (ej. `"8 x 8"`, `"21 x 29.7"`). |
| `entranPorMetro` | `Integer` / `INT` | Opcional | Cantidad de estampas que caben en 1 metro lineal de rollo (utilizado en `DTF`). |
| `costoInsumoTotal` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($\ge 0.00$) | Costo total de producción de la prenda estampada (remera base + costo de impresión). |
| `precioTramo1` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($> 0.00$) | Precio unitario minorista (1 a 4 prendas en Sublimación, o precio único fijo en DTF). |
| `precioTramo2` | `BigDecimal` / `DECIMAL(12,2)` | Opcional | Precio unitario semi-mayorista (5 a 9 prendas en Sublimación). |
| `precioTramo3` | `BigDecimal` / `DECIMAL(12,2)` | Opcional | Precio unitario mayorista (10 o más prendas en Sublimación). |
| `activo` | `boolean` / `BOOLEAN` | `NN` (Default: `true`) | Indica si la tarifa está vigente para nuevas cotizaciones. |

---

### 6.6. Entidad: `Producto` (Tabla `productos`)
Representa todo artículo publicado en el catálogo comercial (prendas lisas, productos personalizables y packs digitales descargables).

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `int` / `INT` | `PK`, `NN`, Autoincremental | Identificador único del producto de catálogo. |
| `nombre` | `String` / `VARCHAR(255)` | `NN` | Título comercial del producto en la tienda. |
| `descripcion` | `String` / `VARCHAR(2000)` | Opcional | Detalle de características, tela o contenido del pack digital. |
| `tipo` | `Enum (TipoProducto)` / `VARCHAR(40)` | `NN` | Modalidad comercial (`FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK`). |
| `categoriaComercial` | `Enum (CategoriaProducto)` / `VARCHAR(30)` | `NN` | Rubro del catálogo (`TEXTIL`, `TAZA`, `DIGITAL`). |
| `tecnicaDefault` | `Enum (TecnicaEstampado)` / `VARCHAR(30)` | `NN` | Técnica predeterminada del producto (`SUBLIMACION`, `DTF`, `NONE`). |
| `precioFijo` | `BigDecimal` / `DECIMAL(12,2)` | Opcional | Precio de venta fijo para productos que no usan matriz de tarifas (tazas, lisos, packs digitales). |
| `costoFijo` | `BigDecimal` / `DECIMAL(12,2)` | Opcional | Costo unitario fijo asociado al producto. |
| `insumo_base_id` | `Long` / `BIGINT` | `FK (InsumoBase)`, Opcional | Vínculo al insumo físico predeterminado del taller (nulo en `DIGITAL_PACK`). |
| `etiqueta` | `String` / `VARCHAR(80)` | Opcional | Insignia comercial destacada en el catálogo (ej. *"Más vendido"*, *"Nuevo"*). |
| `talles` | `String` / `VARCHAR(255)` | Opcional | Lista de talles habilitados separados por coma (ej. `"S,M,L,XL"`). |
| `archivoDigitalKey` | `String` / `VARCHAR(500)` | Opcional | Clave de almacenamiento privado (`private/packs-digitales/...`) del archivo `.rar`/`.zip`/`.pdf`. |
| `archivoDigitalNombre` | `String` / `VARCHAR(255)` | Opcional | Nombre original del archivo descargable del pack digital. |
| `archivoDigitalContentType` | `String` / `VARCHAR(120)` | Opcional | Tipo MIME del archivo digital (ej. `application/vnd.rar`, `application/zip`). |
| `archivoDigitalTamanoBytes` | `Long` / `BIGINT` | Opcional | Peso del archivo digital en bytes. |
| `imagenPortadaUrl` | `String` / `VARCHAR(500)` | Opcional | Ruta o URL pública (`public/...`) de la imagen de portada del producto. |
| `publicado` | `boolean` / `BOOLEAN` | `NN` (Default: `true`) | Define si el producto es visible en la tienda pública. |
| `activo` | `boolean` / `BOOLEAN` | `NN` (Default: `true`) | Estado de vigencia del producto (baja lógica). |
| `fechaCreacion` | `LocalDateTime` / `TIMESTAMP` | `NN` | Fecha y hora de alta en el catálogo. |

---

### 6.7. Entidad: `ProductoVariante` (Tabla `producto_variantes`)
Define las combinaciones visuales y de talle/color asociadas a un `Producto` del catálogo (incluyendo la foto de mockup por color para el editor).

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único de la variante. |
| `producto_id` | `int` / `INT` | `FK (Producto)`, `NN` | Producto padre al que pertenece la variante. |
| `color` | `String` / `VARCHAR(100)` | Opcional | Nombre o código del color de la variante. |
| `talle` | `String` / `VARCHAR(50)` | Opcional | Talle específico de la variante. |
| `modelo` | `String` / `VARCHAR(100)` | Opcional | Corte o modelo (ej. *Unisex*, *Entallada*, *Niño*). |
| `stock` | `int` / `INT` | `NN` (Default: `0`) | Stock referencial de la variante. |
| `foto` | `String` / `LONGTEXT` | Opcional | Imagen o mockup específico del color de la variante. |

---

### 6.8. Entidad: `Pedido` (Tabla `pedidos`)
Cabecera de una orden de compra (web o presencial). Consolida el estado operativo, los importes contables y el saldo pendiente.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `int` / `INT` | `PK`, `NN`, Autoincremental | Identificador interno del pedido. |
| `codigo` | `String` / `VARCHAR(40)` | `UK`, `NN` | Código legible único del pedido (ej. `MZ-2026-A1B2C3D4` o `MZ-POS-2026-...`). |
| `cliente_id` | `int` / `INT` | `FK (Cliente)`, Opcional | Cliente comprador asociado al pedido. |
| `canal` | `Enum (CanalPedido)` / `VARCHAR(20)` | `NN` | Canal de origen de la venta (`WEB` o `PRESENCIAL`). |
| `estadoV3` | `Enum (EstadoPedidoV3)` / `VARCHAR(30)` | `NN` | Estado actual en la máquina de estados operativa/financiera. |
| `totalDecimal` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($\ge 0.00$) | Importe total de venta del pedido sumando todos sus ítems. |
| `costoTotal` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($\ge 0.00$) | Suma de los costos de insumos de todos los ítems (visible solo para `ADMIN`). |
| `gananciaEstimada` | `BigDecimal` / `DECIMAL(12,2)` | `NN` | Margen neto real del pedido (`totalDecimal - costoTotal`). |
| `montoPagado` | `BigDecimal` / `DECIMAL(12,2)` | `NN` (Default: `0.00`) | Suma acumulada de todos los pagos acreditados sobre el pedido. |
| `saldoPendiente` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($\ge 0.00$) | Deuda restante (`totalDecimal - montoPagado`). Debe ser `0.00` para entregar o descargar. |
| `pagado` | `boolean` / `BOOLEAN` | `NN` (Default: `false`) | `true` cuando el pedido se encuentra saldado al 100% (`saldoPendiente == 0.00`). |
| `requiereReposicion` | `boolean` / `BOOLEAN` | `NN` (Default: `false`) | `true` si al descontar stock algún `InsumoBase` quedó en negativo (alerta *"A Producir"*). |
| `stockDescontado` | `boolean` / `BOOLEAN` | `NN` (Default: `false`) | Controla que el inventario físico se descuente una única vez al acreditarse el primer pago. |
| `formaEntrega` | `String` / `VARCHAR(30)` | `NN` | Modalidad de entrega pactada (`retiro`, `envio`, `digital`). |
| `direccionEntrega` | `String` / `VARCHAR(500)` | Opcional | Domicilio de envío (obligatorio cuando `formaEntrega == envio`). |
| `emailContacto` | `String` / `VARCHAR(255)` | Opcional | Correo electrónico receptor de las notificaciones del pedido. |
| `notas` | `String` / `VARCHAR(2000)` | Opcional | Observaciones generales del cliente o del operador de mostrador. |
| `mpPreferenceId` | `String` / `VARCHAR(120)` | Opcional | Identificador de la preferencia de pago generada en Mercado Pago Checkout Pro. |
| `fechaCreacion` | `LocalDateTime` / `DATETIME` | `NN` | Fecha y hora de creación del pedido. |
| `fechaInicioProduccion` | `LocalDateTime` / `DATETIME` | Opcional | Fecha y hora en que el taller pasó el pedido a `EN_PRODUCCION`. |
| `fechaEntrega` | `LocalDate` / `DATE` | Opcional | Fecha estimada o efectiva de entrega. |

---

### 6.9. Entidad: `PedidoItem` (Tabla `pedido_items`)
Representa cada renglón o línea de detalle dentro de un `Pedido`, guardando el snapshot histórico de precios y costos aplicados en el momento de la compra.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `int` / `INT` | `PK`, `NN`, Autoincremental | Identificador único del renglón del pedido. |
| `pedido_id` | `int` / `INT` | `FK (Pedido)`, `NN` | Pedido padre al que pertenece el ítem. |
| `productoId` | `int` / `INT` | `NN` | Identificador del `Producto` comercializado. |
| `nombreProducto` | `String` / `VARCHAR(255)` | `NN` | Copia histórica del nombre del producto al momento de la venta. |
| `tarifaEstampadoId` | `Long` / `BIGINT` | `FK (TarifaEstampado)`, Opcional | Tarifa de estampado aplicada (en prendas personalizadas). |
| `insumoBaseId` | `Long` / `BIGINT` | `FK (InsumoBase)`, Opcional | Insumo físico concreto que se descuenta del stock (talle y color elegidos). |
| `tecnicaAplicada` | `Enum (TecnicaEstampado)` / `VARCHAR(30)` | Opcional | Técnica utilizada en la línea (`SUBLIMACION`, `DTF`, `NONE`). |
| `talle` | `String` / `VARCHAR(50)` | Opcional | Snapshot del talle seleccionado por el cliente. |
| `color` | `String` / `VARCHAR(100)` | Opcional | Snapshot del color seleccionado por el cliente. |
| `cantidad` | `int` / `INT` | `NN` ($\ge 1$) | Cantidad de unidades compradas de este ítem. |
| `precioUnitarioAplicado` | `BigDecimal` / `DECIMAL(12,2)` | `NN` | Precio unitario final congelado al confirmar la compra (con tramo de descuento aplicado). |
| `costoUnitarioAplicado` | `BigDecimal` / `DECIMAL(12,2)` | `NN` | Costo unitario de insumo congelado al momento de la compra (oculto para `EMPLEADO`). |
| `subtotalDecimal` | `BigDecimal` / `DECIMAL(12,2)` | `NN` | Importe total de la línea (`precioUnitarioAplicado * cantidad`). |
| `notas` | `String` / `VARCHAR(1000)` | Opcional | Instrucciones de diseño específicas para esta prenda. |
| `descargaHabilitada` | `boolean` / `BOOLEAN` | `NN` (Default: `false`) | En `DIGITAL_PACK`, pasa a `true` únicamente cuando `Pedido.saldoPendiente == 0.00`. |
| `descargasRealizadas` | `int` / `INT` | `NN` (Default: `0`) | Contador de veces que el cliente descargó el pack digital. |
| `ultimaDescargaEn` | `LocalDateTime` / `DATETIME` | Opcional | Fecha y hora de la última descarga exitosa del pack digital. |

---

### 6.10. Entidad: `DetallePedidoArchivo` (Tabla `detalle_pedido_archivos`)
Almacena la referencia al archivo gráfico privado subido por el cliente para cada cara de un `PedidoItem`, junto con las coordenadas geométricas definidas en el editor visual.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único del archivo adjunto. |
| `pedido_item_id` | `int` / `INT` | `FK (PedidoItem)`, `NN` | Ítem del pedido al que corresponde este diseño. |
| `cara` | `Enum (CaraDiseno)` / `VARCHAR(20)` | `NN` | Ubicación de la estampa en la prenda (`UNICA`, `FRENTE`, `ESPALDA`). |
| `storageKey` | `String` / `VARCHAR(512)` | `UK`, `NN` | Ruta privada en el almacenamiento de objetos (`private/disenos-clientes/...`). |
| `nombreOriginal` | `String` / `VARCHAR(255)` | `NN` | Nombre original del archivo subido por el cliente (`logo.png`, `diseno.pdf`). |
| `contentType` | `String` / `VARCHAR(120)` | Opcional | Tipo MIME validado (`image/png`, `image/jpeg`, `application/pdf`). |
| `tamanoBytes` | `Long` / `BIGINT` | Opcional | Peso del archivo gráfico en bytes. |
| `posXPct` | `BigDecimal` / `DECIMAL(6,2)` | Opcional ($0.00 \text{ a } 100.00$) | Posición horizontal relativa (%) dentro del área imprimible del lienzo. |
| `posYPct` | `BigDecimal` / `DECIMAL(6,2)` | Opcional ($0.00 \text{ a } 100.00$) | Posición vertical relativa (%) dentro del área imprimible del lienzo. |
| `anguloGrados` | `BigDecimal` / `DECIMAL(6,2)` | Opcional ($-180.00 \text{ a } 180.00$) | Ángulo de rotación aplicado al diseño en grados. |
| `anchoCm` | `BigDecimal` / `DECIMAL(6,2)` | Opcional ($> 0.00$) | Ancho físico de impresión resultante en centímetros. |
| `altoCm` | `BigDecimal` / `DECIMAL(6,2)` | Opcional ($> 0.00$) | Alto físico de impresión resultante en centímetros. |
| `dpiCalculado` | `Integer` / `INT` | Opcional ($\ge 0$) | Resolución efectiva estimada en puntos por pulgada (DPI) para control de calidad en taller. |

---

### 6.11. Entidad: `Pago` (Tabla `pagos`)
Representa cada cobro (seña del 50%, pago total del 100% o saldo restante) registrado a favor de un `Pedido`.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `int` / `INT` | `PK`, `NN`, Autoincremental | Identificador único del pago. |
| `pedido_id` | `int` / `INT` | `FK (Pedido)`, `NN` | Pedido que se está abonando. |
| `cliente_id` | `int` / `INT` | `FK (Cliente)`, Opcional | Cliente que efectuó el pago. |
| `montoDecimal` | `BigDecimal` / `DECIMAL(12,2)` | `NN` ($> 0.00$) | Importe exacto cobrado en la transacción. |
| `metodo` | `String` / `VARCHAR(40)` | `NN` | Medio de pago utilizado (`MERCADO_PAGO`, `EFECTIVO`, `TRANSFERENCIA`). |
| `tipoPago` | `Enum (TipoPago)` / `VARCHAR(30)` | `NN` | Concepto del cobro (`SENA_50`, `TOTAL_100`, `SALDO_RESTANTE`). |
| `canalRecepcion` | `String` / `VARCHAR(40)` | Opcional | Origen donde se registró el cobro (`Mercado Pago`, `Mostrador`, `Caja`). |
| `referenciaComprobante` | `String` / `VARCHAR(120)` | Opcional | Número de operación o referencia de recibo manual. |
| `mpPaymentId` | `String` / `VARCHAR(120)` | `UK`, Opcional | ID único de transacción en Mercado Pago (garantiza que un webhook no se acredite dos veces). |
| `registradoPorId` | `Long` / `BIGINT` | `FK (Usuario)`, Opcional | ID del `EMPLEADO` o `ADMIN` que cobró en mostrador o caja (nulo si fue webhook automático). |
| `fechaHora` | `LocalDateTime` / `DATETIME` | `NN` | Fecha y hora exacta de acreditación del pago. |

---

### 6.12. Entidad: `NotificacionEmail` (Tabla `notificaciones_email`)
Bitácora de auditoría de los correos electrónicos automáticos enviados a los clientes.

| Atributo | Tipo de Dato | Restricciones | Descripción |
| :--- | :--- | :--- | :--- |
| `id` | `Long` / `BIGINT` | `PK`, `NN`, Autoincremental | Identificador único de la notificación. |
| `pedido_id` | `int` / `INT` | `FK (Pedido)`, `NN` | Pedido sobre el que se informa al cliente. |
| `destinatario` | `String` / `VARCHAR(255)` | `NN` | Dirección de correo electrónico del destinatario. |
| `tipo` | `Enum (TipoNotificacionEmail)` / `VARCHAR(30)` | `NN` | Motivo del correo (`PAGO_CONFIRMADO`, `PEDIDO_TERMINADO`). |
| `estado` | `Enum (EstadoNotificacionEmail)` / `VARCHAR(20)` | `NN` | Estado de entrega SMTP (`PENDIENTE`, `ENVIADO`, `ERROR`). |
| `intentos` | `int` / `INT` | `NN` (Default: `0`) | Cantidad de intentos de envío realizados. |
| `ultimoError` | `String` / `TEXT` | Opcional | Mensaje técnico del fallo en caso de error de conexión con el servidor de correo. |
| `fechaCreacion` | `LocalDateTime` / `DATETIME` | `NN` | Fecha de generación del aviso. |
| `fechaEnvio` | `LocalDateTime` / `DATETIME` | Opcional | Fecha y hora en que el correo se envió con éxito. |

---

### 6.13. Entidades de Configuración y Simulación Administrativa
* **`ConfiguracionPago` (Tabla `configuracion_pago`):** Registro único (`id = 1`) donde el `ADMIN` parametriza los datos bancarios para transferencias: `titular` (`VARCHAR(140)`), `alias` (`VARCHAR(100)`), `cbu` (`VARCHAR(40)`), `banco` (`VARCHAR(120)`), `whatsappComprobante` (`VARCHAR(30)`), `instruccionesExtra` (`VARCHAR(400)`) y `actualizadoEn` (`DATETIME`).
* **`CalculadoraCostosConfig` (Tabla `calculadora_costos_config`):** Parámetros del simulador interno de costos (`costoMetroDtf`, `margenDtfPct`, `mermaDtfPct`, `redondeoDtf`, `costoHojaA4Sublimacion`, `costoBajadaPlancha`, `margenSubTramo1Pct`, `margenSubTramo2Pct`, `margenSubTramo3Pct`, `redondeoSublimacion`).
* **`CalculadoraDimensionPrecio` (Tabla `calculadora_dimension_precio`):** Dimensiones de estampado para presupuestos *"solo diseño"* (`tecnica`, `nombre`, `medidaCm`, `entranPorMetro`, `factorHojaA4`, `bajadasPlancha`, `costoUnitario`, `precioTramo1`, `precioTramo2`, `precioTramo3`, `activo`).

---

### 6.14. Diccionario de Dominios / Tipos Enumerados (`Enums`)

| Enumeración | Valores Permitidos | Significado en el Dominio |
| :--- | :--- | :--- |
| **`Rol`** | `ADMIN`, `EMPLEADO`, `CLIENTE` | Roles de seguridad: administración total, operación de taller/caja (sin ver costos/ganancias) y comprador web. |
| **`CanalPedido`** | `WEB`, `PRESENCIAL` | Indica si el pedido ingresó por el carrito online o por el mostrador del local. |
| **`EstadoPedidoV3`** | `PENDIENTE_PAGO`, `SENADO`, `PAGADO_DISPONIBLE`, `PENDIENTE_SENA`, `CONFIRMADO`, `EN_PRODUCCION`, `TERMINADO`, `ENTREGADO`, `CANCELADO` | Estados del ciclo de vida del pedido (tanto para órdenes físicas de taller como para compras de packs digitales). |
| **`TipoProducto`** | `FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK` | Define si el producto se vende sin estampar, si requiere diseño/taller o si es un archivo descargable. |
| **`CategoriaProducto`** | `TEXTIL`, `TAZA`, `DIGITAL` | Agrupación comercial del catálogo público. |
| **`TecnicaEstampado`** | `SUBLIMACION`, `DTF`, `NONE` | Método de impresión térmica aplicado (o `NONE` para prendas lisas y packs digitales). |
| **`CategoriaInsumo`** | `TEXTIL_SUBLIMACION`, `TEXTIL_DTF`, `TAZA`, `CONSUMIBLE` | Clasificación del inventario físico del taller. |
| **`TipoMovimientoStock`** | `VENTA`, `CANCELACION`, `REPOSICION`, `BAJA_CONSUMIBLE`, `AJUSTE` | Motivo que respalda cada variación en `MovimientoStock`. |
| **`TipoPago`** | `SENA_50`, `TOTAL_100`, `SALDO_RESTANTE` | Modalidad del cobro: anticipo del 50%, pago total inicial del 100% o cancelación del saldo adeudado. |
| **`MetodoPago`** | `MERCADO_PAGO`, `EFECTIVO` | Medio de pago utilizado en caja o pasarela online. |
| **`FormaEntrega`** | `RETIRO`, `ENVIO`, `DIGITAL` | Forma en que el cliente recibe su compra (retiro en local, envío a domicilio o descarga web). |
| **`CaraDiseno`** | `UNICA`, `FRENTE`, `ESPALDA` | Lado de la prenda al que corresponde un archivo gráfico en `DetallePedidoArchivo`. |
| **`TramoSublimacion`** | `NINGUNO`, `TRAMO_1_MINORISTA`, `TRAMO_2_SEMI_MAYORISTA`, `TRAMO_3_MAYORISTA` | Escala de descuento por volumen según la suma de prendas sublimadas ($1\text{-}4$, $5\text{-}9$, $10+$). |
| **`TipoNotificacionEmail`** | `PAGO_CONFIRMADO`, `PEDIDO_TERMINADO` | Evento de negocio que dispara el envío de correo electrónico automático al cliente. |
| **`EstadoNotificacionEmail`** | `PENDIENTE`, `ENVIADO`, `ERROR` |Resultado del intento de envío del correo electrónico mediante SMTP. |

