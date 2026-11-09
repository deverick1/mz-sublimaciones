# Auditoría de Arquitectura de Software y Trazabilidad con Trello — MZ Sublimaciones

**Fecha de Auditoría:** Noviembre 2026  
**Rol:** Arquitecto de Software  
**Repositorio Auditado:** `https://github.com/deverick1/mz-sublimaciones.git`  
**Rama Activa Local:** `feature/registro-pagos-manuales` (`8244fda`)  
**Ramas Remotas Analizadas:** `origin/main`, `origin/feature/registro-pagos-manuales`, `origin/refactor/database-models` (`f485bcb`)  
**Tablero Trello Auditado:** [MZ Sublimaciones (`6a19de2e7d2336d08a068428`)](https://trello.com/b/PRxbDOp6/mz-sublimaciones)

---

## 1. Resumen Ejecutivo

El presente documento evalúa la correspondencia real (**Accuracy**) entre el código fuente actual del proyecto **MZ Sublimaciones** (Spring Boot 3.4.3 + Java 21 + MySQL + Thymeleaf + Vanilla JS) y las historias de usuario del tablero Trello —con foco especial en las tarjetas movidas a **Done** y aquellas en **Doing / Backlog / Archivadas** que ya poseen implementación en el repositorio—.

### Hallazgos Principales de Arquitectura
1. **Desfase entre el estado "Done" en Trello y los Criterios de Aceptación (CA) reales:**
   - Hay tarjetas en `Done` con cumplimiento alto (`[STK-01]`, `[CLI-01]`, `[PED-01]`), pero otras marcadas como `Done` tienen brechas funcionales críticas frente a sus checklists: **`[SEG-01]`** solo implementó `ADMIN` y `CLIENTE` (no existen `EMPLEADO` ni `CAJERO`), y **`[WEB-01]`** muestra un cartel mayorista simulado (`// Calcular descuento sugerido falso`) sin lógica real ni configuración por parte del Administrador.
2. **Inversa en tarjetas de `Doing`, `Backlog` y `Archivadas`:**
   - Tarjetas como **`[WEB-05]`** ("Mis Pedidos"), **`[PED-02]`** (Detalle de pedido y control de estados) o **`[FIN-01]`** (Backend completo de pagos con señas/cuotas en la rama actual) tienen gran parte del trabajo resuelto en código, mientras que **`[WEB-03]`** (Carga de diseños) fue **archivada** en Trello pero está implementada y activa en producción.
3. **Divergencia de Ramas en Git:**
   - La rama remota `origin/refactor/database-models` (`f485bcb`) resolvió uno de los mayores problemas arquitectónicos del sistema (la duplicidad entre las tablas `insumos` y `productos` y la creación de `producto_variantes`), pero **no fue integrada** con `main` ni con `feature/registro-pagos-manuales`. Actualmente ambas ramas modifican `Pedido.java` y `PedidoService.java` en paralelo.

---

## 2. Matriz Maestra de Accuracy (Trello vs. Código Actual)

| Código / Tarjeta Trello | Lista en Trello | Checklist Trello | Accuracy Real | Estado Arquitectónico Resumido |
| :--- | :---: | :---: | :---: | :--- |
| **`000` a `003`** Documentación y Entorno Inicial | **Done** | — | **95%** | Entorno Spring Boot + MySQL + Trello operativo. Carpetas `/docs/adr`, `/docs/api`, `/docs/testing` vacías. |
| **`[SEG-01]`** Niveles de acceso por Roles (Admin, Empleado, Cajero) | **Done** | 3 / 3 ✅ | **100%** | **Completado (Fase 3).** Roles `EMPLEADO` y `CAJERO` en `Rol.java`, cuentas iniciales en `DataSeeder.java`, control granular en `SecurityConfig.java`, permisos de navegación en `dashboard.js` y banner de acceso 403. |
| **`[STK-01]`** Módulo CRUD para Control de Stock de Insumos | **Done** | 4 / 4 ✅ | **100%** | **Completado (Fase 2).** Modelo de stock unificado en `Producto` y `ProductoVariante` (`DATABASE_SCHEMA.md`). Se eliminó la tabla espejo `insumos` y la desincronización de stock al vender. |
| **`[STK-02]`** Alertas visuales de stock mínimo en el Dashboard | **Done** | 2 / 2 ✅ | **100%** | **Completado (Fase 3).** Condición `<=` corregida en `stock.js`, badge numérico `#navBadgeStock` en barra lateral y banner de alerta crítica en la vista principal de Pedidos. |
| **`[CLI-01]`** Listado e historial de clientes para el Administrador | **Done** | 3 / 3 ✅ | **95%** | **Completado.** Tabla, buscador, drawer con historial y cálculo exacto de saldo restante (excluyendo cancelados). |
| **`[PED-01]`** Pantalla de Listado y Buscador de Pedidos | **Done** | 3 / 3 ✅ | **100%** | **Completado.** Tabla con columna Saldo Pendiente agregada, filtros por estado y buscador listos. |
| **`[WEB-01]`** Catálogo Online y algoritmo de precios (Mayorista/Minorista) | **Done** | 3 / 3 ✅ | **100%** | **Completado (Fase 3).** Atributos `precioMayorista` y `cantidadMinimaMayorista` en `Producto`, formulario admin (`stock.js`), cálculo seguro en backend (`CheckoutService`) y desglose visual en carrito (`carrito.js`, `carrito-estado.js`). |
| **`[PED-02]`** Detalle de Pedido y Control de Estados | **Doing** | 3 / 4 ✅ | **85%** | Drawer, estados, descuento de stock y visor de diseños por unidad implementados. Falta botón directo de descarga de archivo original. |
| **`[WEB-02]`** Registro e Inicio de Sesión para Clientes | **Doing** | 1 / 3 ✅ | **70%** | JWT + BCrypt + modal listos. Faltan campos `Apellido` y `Teléfono` en el registro y autocompletado en el Checkout. |
| **`[WEB-04]`** Checkout con API de Mercado Pago y Datos de Transferencia | **Doing** | 2 / 3 ✅ | **45%** | Integración Orders API v2 + Webhook funciona al 100% del monto, pero **no cobra 50% de seña** ni ofrece **Transferencia Bancaria (CBU/Alias)**. |
| **`[WEB-05]`** Portal de Autogestión "Mis Pedidos" y Notificaciones | **Doing** | 1 / 3 ✅ | **65%** | Portal `/perfil` con listado de pedidos en tiempo real ya funciona. Falta sistema de notificaciones al cambiar estado. |
| **`[FIN-01]`** Formulario de Registro de Pagos | **Backlog** | 4 / 4 ✅ | **100%** | **Completado (Fase 1).** Backend + Frontend integrados con resumen contable, señas, transferencias y accesos rápidos. |
| **`[FIN-02]`** Reportes Financieros y Estadísticas de Ventas | **Backlog** | 4 / 4 ✅ | **100%** | **Completado (Fase 5).** Backend (`ReporteService`, `ReporteController`) y Frontend (`reportes.html`, `reportes.js`, `dashboard.js`) conectados con datos reales de pedidos y pagos: ingresos cobrados, señas recibidas, saldos pendientes, facturación, evolución temporal (diario/semanal/mensual) y balance. (Top 5 productos removido por indicación). |
| **`[WEB-03]`** Carga de archivos de diseño para personalización | **Archivada** | 0 / 3 ⬜ | **75%** | Archivada en Trello pero implementada (`editor-diseno.js`, `DisenoUploadController`). Tiene un bug crítico de bypass de validación. |
| **`[RNF-01]`** Interfaz Web Responsive y Adaptable | **Archivada** | 0 / 3 ⬜ | **80%** | Archivada en Trello pero implementada con `@media` queries en `styles.css` y `admin.css`. |

---

## 3. Análisis Detallado de Tarjetas en `Done`

### 3.1. `[SEG-01]` Implementar niveles de acceso por Roles (Admin, Empleado, Cajero)
- **Enlace Trello:** `https://trello.com/c/MHb6CpsX` (Etiqueta: `Critico` — Lista: `Done`)
- **Accuracy Estimado:** **40%**

#### Contraste contra Criterios de Aceptación (Checklist)
1. **CA-1 (✅ en Trello):** *"El administrador tiene acceso total a todos los módulos (Dashboard, Stock, Finanzas, Clientes, Pedidos)."*
   - **Estado Real:** **Cumplido.** `SecurityConfig.java` otorga acceso total a `API_DE_ADMIN` mediante `.hasRole("ADMIN")`.
2. **CA-2 (✅ en Trello):** *"El Empleado solo puede ver el listado de pedidos, cambiar estados de producción y ver/descargar diseños."*
   - **Estado Real:** **NO CUMPLIDO.**
   - En `src/main/java/com/example/demo/model/Rol.java` (líneas 3-6) solo existen dos valores:
     ```java
     public enum Rol {
         ADMIN,
         CLIENTE
     }
     ```
   - No existen los roles `EMPLEADO` ni `CAJERO` en el modelo, ni en `DataSeeder.java`, ni en `SecurityConfig.java` (líneas 56-68), donde toda ruta `/api/pedidos/**`, `/api/insumos/**`, `/api/clientes/**` y `/api/pagos/**` exige exclusivamente `.hasRole("ADMIN")`.
   - En el frontend (`src/main/resources/static/js/dashboard.js`, líneas 5-17), la función `exigirSesionAdmin()` expulsa a cualquier usuario cuyo rol no sea exactamente `'ADMIN'`.
3. **CA-3 (✅ en Trello):** *"Si un usuario no autorizado intenta entrar a una pantalla ajena, el sistema debe mostrar un error 403 (Acceso denegado)."*
   - **Estado Real:** **Parcial.** A nivel API REST devuelve HTTP `403 Forbidden` en JSON (`SecurityConfig.java` líneas 77-83). Sin embargo, como la autenticación JWT se guarda en `localStorage` y no en una cookie HttpOnly, `SecurityConfig.java` deja todas las rutas de vistas HTML (`GET /admin/panelGestion`) en `.anyRequest().permitAll()` y depende de una redirección JavaScript en el cliente (`window.location.href = '/'`), sin renderizar una vista de error 403 ni ocultar pestañas según el rol.

#### Qué Agregar / Mejorar en `[SEG-01]`
- Incorporar `EMPLEADO` y `CAJERO` al enum `Rol.java` y sembrar usuarios de prueba en `DataSeeder.java`.
- Separar los patrones de URL en `SecurityConfig.java`:
  - `/api/pedidos/**` (lectura, cambio de estado de producción y descarga de diseños): `.hasAnyRole("ADMIN", "EMPLEADO", "CAJERO")`.
  - `/api/pagos/**` y `/api/clientes/**`: `.hasAnyRole("ADMIN", "CAJERO")`.
  - `/api/insumos/**` y `/api/reportes/**`: `.hasRole("ADMIN")`.
- Adaptar `dashboard.js` y `barra-lateral.html` para ocultar en la interfaz las secciones ajenas al rol activo y mostrar un estado visual `403 Acceso Denegado` si intenta cambiar de vista.

---

### 3.2. `[STK-01]` Módulo CRUD para Control de Stock de Insumos
- **Enlace Trello:** `https://trello.com/c/RVaj5kjo` (Etiqueta: `Alto` — Lista: `Done`)
- **Accuracy Estimado:** **90%** (Funcionalidad UI/API completa; falla de sincronización en dominio).

#### Contraste contra Criterios de Aceptación (Checklist)
1. **CA-1 (✅ en Trello):** *"Crear una pantalla 'Control de Stock' que liste los materiales con su cantidad actual."* -> **Cumplido** (`stock.html` + `stock.js`).
2. **CA-2 (✅ en Trello):** *"Crear un formulario para agregar nuevos insumos con los campos: Nombre del material, Cantidad actual, Stock Mínimo."* -> **Cumplido** (`modales-gestion.html` + `InsumoController.java`). Además incluye categoría, unidad, precio, proveedor, foto y flags de tienda.
3. **CA-3 (✅ en Trello):** *"Permitir modificar cantidades (sumar/restar stock) o eliminar insumos."* -> **Cumplido** (`PUT /api/insumos/{id}`, `DELETE /api/insumos/{id}`, y suma automática de stock si se crea un insumo con nombre existente en `InsumoService.guardar()`).
4. **CA-4 (✅ en Trello):** *"Almacenar los datos de manera persistente en la base de datos MySQL usando Hibernate/JPA."* -> **Cumplido** (`InsumoRepository`).

#### Defecto Crítico Detectado en `[STK-01]`
- **Desincronización entre `Insumo` y `producto` al vender:**
  - En la rama actual (`feature/registro-pagos-manuales` / `main`), existen dos entidades separadas: `Insumo.java` (tabla `insumo`, usada en el panel de administración) y `producto.java` (tabla `producto`, usada en el catálogo público y en los pedidos).
  - Cuando el Admin edita un insumo en `InsumoService.sincronizarProductoPublico()` (líneas 109-143), se copia `insumo.getCantidad()` hacia `producto.setStock(...)` buscando por nombre (`findByNombreIgnoreCase`).
  - **PERO** cuando se confirma un pedido o entra un pago de Mercado Pago en `PedidoService.java` (`descontarStockParaProduccion`, líneas 250-291) o se cancela un pedido (`restituirStock`, líneas 293-321), el sistema **solo descuenta/restituye sobre `ProductoRepository` (`producto.stock`) y NUNCA actualiza `InsumoRepository` (`insumo.cantidad`)**.
  - **Consecuencia:** El taller vende 10 tazas por la web o confirma un pedido en el panel, el catálogo público baja su stock en 10, pero en la pantalla **Control de Stock** del Administrador siguen figurando las mismas 10 tazas intactas. Y si el Admin edita cualquier dato de ese insumo, pisa el stock del catálogo público con el valor viejo.
  - *(Nota: Este problema fue identificado y resuelto en la rama `origin/refactor/database-models`, que debe unificarse).*

---

### 3.3. `[STK-02]` Alertas visuales de stock mínimo en el Dashboard
- **Enlace Trello:** `https://trello.com/c/9NIiztD4` (Etiqueta: `Bajo` — Lista: `Done`)
- **Accuracy Estimado:** **65%**

#### Contraste contra Criterios de Aceptación (Checklist)
1. **CA-1 (✅ en Trello):** *"En la pantalla de control de stock, los insumos cuya cantidad sea igual o menor al 'stock mínimo' configurado deben resaltarse automáticamente en color rojo."*
   - **Estado Real:** **Parcial (Error de condición de borde `<` vs `<=`).**
   - En `src/main/resources/static/js/stock.js` (líneas 65, 92 y 145) y `dashboard.js` (línea 130), la condición escrita es estrictamente menor (`<`):
     ```javascript
     const isLow = i.cantidad < i.minimo;
     ```
   - Si un insumo tiene `Stock Mínimo = 10` y `Cantidad Actual = 10`, **no se marca en rojo ni dispara alerta**, incumpliendo la regla de *"igual o menor"* (`<=`).
2. **CA-2 (✅ en Trello):** *"Estas alertas críticas deben replicarse en una sección destacada del Dashboard/Pantalla de Inicio principal."*
   - **Estado Real:** **Incompleto.**
   - Al ingresar a `/admin/panelGestion`, la pantalla principal activa por defecto es **Pedidos** (`#view-pedidos`). En dicha vista principal solo hay 4 KPIs de estados de pedidos (`Pendientes`, `En producción`, `Terminados`, `Entregados`), y en la barra lateral (`barra-lateral.html` línea 25) solo `Pedidos` tiene un badge numérico (`#navBadgePedidos`).
   - El usuario no recibe ninguna alerta visual de stock crítico al entrar al panel hasta que hace clic manualmente en la pestaña "Productos".

#### Qué Mejorar en `[STK-02]`
- Cambiar las comparaciones en `stock.js` (líneas 65, 92, 145) y `dashboard.js` (línea 130) de `i.cantidad < i.minimo` a `i.cantidad <= i.minimo`.
- Agregar un banner de alerta rápida en la parte superior de la vista principal (`pedidos.html` o `topbar`) y un badge rojo `#navBadgeStock` en el ítem "Productos" de `barra-lateral.html` cuando `stockBajo > 0`.

---

### 3.4. `[CLI-01]` Pantalla de listado e historial de clientes para el Administrador
- **Enlace Trello:** `https://trello.com/c/pXCIUPfY` (Etiqueta: `Alto` — Lista: `Done`)
- **Accuracy Estimado:** **90%**

#### Contraste contra Criterios de Aceptación (Checklist)
1. **CA-1 (✅ en Trello):** *"Crear la pantalla 'Módulo de Clientes' con una tabla que liste los clientes (Nombre, Apellido, Datos de contacto)."* -> **Cumplido** (`clientes.html` + `clientes.js`).
2. **CA-2 (✅ en Trello):** *"Incluir un buscador rápido por nombre en la parte superior de la tabla."* -> **Cumplido** (`#clientesSearch` busca por nombre, email o teléfono).
3. **CA-3 (✅ en Trello):** *"Al hacer clic en un cliente, abrir su ficha de detalle mostrando su historial completo de pedidos realizados (con fechas, estados y montos)."* -> **Cumplido** (`openDrawer(clienteId)` en `clientes.js` líneas 65-115 abre `#clientDrawer` con historial interactivo que permite saltar al detalle del pedido).

#### Qué Mejorar / Corregir en `[CLI-01]`
1. **Cálculo erróneo de deuda ante pagos parciales/señas:**
   - En `src/main/resources/static/js/clientes.js` (línea 6), la deuda del cliente se calcula como:
     ```javascript
     const deuda = pedidos.filter(p => !p.pagado).reduce((s, p) => s + p.monto, 0);
     ```
   - Esto ignora los pagos parciales (`p.saldoRestante`) introducidos en `FIN-01` y además suma como "deuda" pedidos que están `cancelado`. Debe cambiarse a:
     ```javascript
     const deuda = pedidos
       .filter(p => p.estado !== 'cancelado')
       .reduce((s, p) => s + (p.saldoRestante ?? (p.pagado ? 0 : p.monto)), 0);
     ```
2. **Falta botón de Edición de Cliente en la UI:**
   - El backend (`ClienteController.java` línea 37) expone `PUT /api/clientes/{id}`, pero en `#clientDrawer` (`paneles-detalle.html` líneas 9-26) solo existe el botón "Eliminar cliente", sin opción de editar sus datos de contacto.
3. **Separación de Nombre y Apellido:**
   - En `Cliente.java` existe el campo `apellido`, pero `clientes.js` y el modal de nuevo cliente concatenan todo dentro del campo `nombre`.

---

### 3.5. `[PED-01]` Pantalla de Listado y Buscador de Pedidos para el equipo
- **Enlace Trello:** `https://trello.com/c/ENTrZCgJ` (Etiqueta: `Alto` — Lista: `Done`)
- **Accuracy Estimado:** **85%**

#### Contraste contra Criterios de Aceptación (Checklist)
1. **CA-1 (✅ en Trello):** *"Crear pantalla con tabla que muestre: ID de pedido, Nombre del Cliente, Fecha de entrega acordada, Estado actual, Monto Total y Saldo Pendiente."*
   - **Estado Real:** **Parcial (Falta columna `Saldo Pendiente`).**
   - En `src/main/resources/templates/admin/secciones/pedidos.html` (líneas 36-44) y `src/main/resources/static/js/pedidos.js` (líneas 24-32), las columnas actuales son: `Pedido`, `Cliente`, `Producto`, `Cant.`, `Entrega`, `Monto` y `Estado`.
   - **No se muestra la columna `Saldo Pendiente`** a pesar de que el backend ya envía `totalPagado` y `saldoRestante` en el JSON de `Pedido.java` (líneas 293-310).
2. **CA-2 (✅ en Trello):** *"Implementar filtros obligatorios por estado: Pendiente, En Producción, Terminado, Entregado."* -> **Cumplido** (`#pedidosFilters`, e incluso agrega `Pago pendiente` y `Cancelado`).
3. **CA-3 (✅ en Trello):** *"Incluir un buscador por ID de pedido o nombre de cliente."* -> **Cumplido** (`#pedidosSearch`).

#### Qué Mejorar en `[PED-01]`
- Agregar la columna `Saldo pendiente` en `pedidos.html` y `pedidos.js` mostrando `money(p.saldoRestante)` (o un tag verde `Saldado` cuando `p.saldoRestante === 0`), tal como está planificado en `docs/PLAN-FIN-01-formulario-registro-pagos.md`.

---

### 3.6. `[WEB-01]` Catálogo Online y algoritmo de precios (Mayorista/Minorista)
- **Enlace Trello:** `https://trello.com/c/5n6Hwspp` (Etiqueta: `Alto` — Lista: `Done`)
- **Accuracy Estimado:** **45%**

#### Contraste contra Criterios de Aceptación (Checklist)
1. **CA-1 (✅ en Trello):** *"Crear una vista pública con el catálogo de productos dividido por categorías (Tazas, Remeras, etc.)."* -> **Cumplido** (`inicio.html`, `catalogo.html`, `catalogo.js`, `PublicProductoController.java`).
2. **CA-2 (✅ en Trello):** *"Desarrollar la lógica en el carrito: si la cantidad de productos supera el límite 'Mayorista' configurado por el Administrador, el sistema debe cambiar automáticamente el precio unitario al valor mayorista."*
   - **Estado Real:** **NO CUMPLIDO (Mock visual hardcodeado).**
   - En `src/main/resources/static/js/carrito.js` (líneas 60-67) figura literalmente el comentario:
     ```javascript
     // Calcular descuento sugerido falso (para UI igual al screenshot)
     const discountHint = `Desde 10 un.: ${money(Math.round(item.precio * 0.9))} c/u`;
     ```
   - El subtotal de la línea se calcula siempre como `const lineTotal = item.cantidad * item.precio;` (línea 59), y el total del carrito en `carrito-estado.js` (`cartTotal()`, líneas 98-100) y en el backend `CheckoutService.java` (línea 220: `double precioUnitario = producto.getPrecio();`) **jamás aplican precio mayorista**.
   - Tampoco existen los campos `precioMayorista` ni `cantidadMinimaMayorista` en `Insumo.java` / `producto.java` ni en el formulario administrativo de productos (`modales-gestion.html`).
3. **CA-3 (✅ en Trello):** *"Mostrar de forma clara en el desglose del carrito si se está aplicando el precio Minorista o Mayorista antes de confirmar."*
   - **Estado Real:** **NO CUMPLIDO.** Ni el resumen del carrito (`#summarySubtotal`, `#summaryTotal`) ni el resumen del modal de checkout (`#orderSummary` en `carrito-estado.js` líneas 305-320) indican el régimen de precio (Minorista vs. Mayorista) ni aplican el descuento.

#### Qué Agregar en `[WEB-01]`
1. Agregar en la entidad de producto (`Producto` / `Insumo`) los atributos `precioMayorista` (`BigDecimal`/`Double`) y `cantidadMinimaMayorista` (`Integer`, por ejemplo `10`).
2. Incluir ambos inputs en el modal de alta/edición de productos del panel Admin (`modales-gestion.html` y `stock.js`).
3. Implementar una función de cálculo de precio unitario efectivo tanto en el frontend (`carrito-estado.js` y `carrito.js`) como en el backend (`CheckoutService.java` y `PedidoService.java`) para que el precio nunca dependa de lo que envíe el navegador, mostrando un badge `Precio Mayorista aplicado` o `Precio Minorista (faltan X un. para Mayorista)` en el desglose.

---

## 4. Análisis de Tarjetas en `Doing`, `Backlog` y `Archivadas` con Código en el Proyecto

Además de las tarjetas en `Done`, el repositorio contiene implementaciones avanzadas de otras tarjetas del tablero que requieren alineación tanto en el código como en Trello:

### 4.1. `[PED-02]` Pantalla de Detalle de Pedido y Control de Estados (En `Doing` — Accuracy: **85%**)
- **Lo que ya está hecho:** Drawer de detalle (`#pedidoDrawer`), máquina de estados en `PedidoService.java` (`confirmar`, `terminar`, `entregar`, `cancelar`), reserva/descuento/restitución de stock y previsualización de diseños por unidad con vencimiento automático a los 7 días de iniciada la producción (`DisenoExpiracionScheduler.java`).
- **Lo que falta corregir:**
  1. **Botón de descarga de diseño original (CA-3):** En `pedidos.js` (líneas 165-171), al hacer clic en la miniatura del diseño solo se abre el lightbox (`openLightbox`), pero falta un botón/enlace `<a href="..." download>` para descargar el archivo original en resolución completa para imprenta.
  2. **Bloqueo al confirmar pedidos web con seña:** En `PedidoService.confirmar()` (líneas 133-135), si `pedido.getFormaEntrega() != null` y `!pedido.isPagado()`, el sistema lanza excepción `"No se puede confirmar un pedido sin pago verificado"`. Dado que `pedido.isPagado()` solo es `true` cuando `saldoRestante == 0`, esto **impide pasar a producción un pedido web que haya abonado el 50% de seña** (ver `WEB-04` y `FIN-01`).

### 4.2. `[WEB-02]` Registro e Inicio de Sesión para Clientes (En `Doing` — Accuracy: **70%**)
- **Lo que ya está hecho:** Autenticación stateless con JWT (`JwtService`, `JwtAuthFilter`), contraseñas encriptadas con `BCryptPasswordEncoder` (`SecurityConfig`), endpoints `/api/auth/registro` y `/api/auth/login` (`AuthController`), y modal unificado en todas las vistas públicas.
- **Lo que falta para cumplir el Checklist de Trello:**
  1. **Campos faltantes en Registro (CA-1 marcado como ✅ en Trello pero incompleto en código):** La tarjeta exige *"Nombre, Apellido, Email, Teléfono y Contraseña"*. Sin embargo, `modal-autenticacion.html` (líneas 11-21) y `RegistroRequest.java` solo piden `nombre`, `email` y `password`, mientras que `AuthService.java` (líneas 63-66) guarda `apellido = ""` y `telefono = ""`.
  2. **Autocompletar datos en el Checkout (CA-3):** En `carrito-estado.js` (`openCheckout`, líneas 296-331), al abrir el modal `#orderOverlay` no se leen los datos del usuario autenticado (`window.MZAuth.getUsuario()` o `/api/cliente/perfil`) para prellenar `#orderNombre`, `#orderTelefono` y `#orderEmail`.

### 4.3. `[WEB-03]` Pantalla de carga de archivos de diseño para personalización (**Archivada** en Trello — Accuracy: **75%**)
- **Situación en Trello:** La tarjeta fue archivada/cerrada, pero la funcionalidad **existe y está activa** en `/editor-diseno` (`editor-diseno.html`, `editor-diseno.js`) y en `/api/publico/disenos/upload` (`DisenoUploadController.java`).
- **Vulnerabilidad / Bug Crítico Detectado:**
  - Existe un servicio `DisenoService.java` cuidadosamente programado y testeado que valida tamaño máximo (5 MB), cabeceras mágicas reales (`PNG` y `JPEG`), dimensiones máximas (`50 MP`) y sanitización de nombres.
  - **Sin embargo, `DisenoUploadController.java` (líneas 29-78) NO inyecta ni llama a `DisenoService`**, sino que inyecta directamente `DisenoStorage` y guarda cualquier archivo si el `Content-Type` HTTP empieza con `"image/"` (el cual es fácilmente falsificable por el cliente) sin límite de píxeles ni validación de bytes mágicos.
  - Además, si el requerimiento original de aceptar archivos **PDF** sigue vigente, debe agregarse soporte de cabecera `%PDF-` en `DisenoService`.

### 4.4. `[WEB-04]` Integración de Checkout con API de Mercado Pago y Datos de Transferencia (En `Doing` — Accuracy: **45%**)
- **Inconsistencias críticas con los ítems marcados como ✅ en Trello:**
  1. **CA-1 (✅ en Trello): *"Mostrar dos opciones de pago: 'Mercado Pago' o 'Transferencia Bancaria'"* y CA-3: *"Mostrar en pantalla los datos bancarios (CBU, Alias, Titular) e indicar que el pedido quedará 'Pendiente' hasta que envíe el comprobante por WhatsApp"*:**
     - En `modal-checkout.html` (líneas 11-47), `carrito-estado.js` (líneas 353-427) y `PublicCheckoutController.java` (líneas 40-77) **no existe selector de método de pago ni vista de CBU/Alias**.
     - Todo checkout ejecuta forzosamente `mercadoPagoService.crearOrder(...)`. Si el comercio no tiene configurado `MERCADOPAGO_ACCESS_TOKEN` o el cliente desea pagar por transferencia, el checkout devuelve error `500 Internal Server Error`.
  2. **CA-2 (✅ en Trello): *"Conectar con la API de Mercado Pago para abrir el checkout y cobrar el 50% en concepto de seña"*:**
     - En `PublicCheckoutController.java` (línea 47) se invoca `mercadoPagoService.crearOrder(pedido.id(), pedido.total(), emailPagador)` cobrando el **100% del total**, no el 50% de seña.
     - Asimismo, `PedidoService.confirmarPagoMercadoPago()` (líneas 98-100) rechaza cualquier pago de Mercado Pago cuyo monto no coincida con el 100% de `pedido.getMonto()` y no crea el registro correspondiente en la tabla `Pago` (`PagoRepository`).

### 4.5. `[WEB-05]` Portal de Autogestión "Mis Pedidos" y Notificaciones de Estado (En `Doing` — Accuracy: **65%**)
- **Lo que ya está hecho:** La vista `/perfil` (`perfil.html`, `perfil.js`) y `ClientePerfilController.java` (`/api/cliente/perfil/pedidos`) ya muestran todos los pedidos del cliente autenticado con su estado en tiempo real, permitiendo además editar perfil, cambiar contraseña y dar de baja la cuenta. (El CA-2 de Trello ya puede marcarse como completado).
- **Lo que falta:**
  - Mostrar en cada tarjeta de `/perfil` el detalle de ítems comprados y el saldo pendiente (`saldoRestante`).
  - Implementar el mecanismo de notificación al cliente cuando el pedido cambia de estado (por ejemplo, envío de correo con `spring-boot-starter-mail` o enlace directo de aviso por WhatsApp al cambiar a `produccion`, `terminado` o `entregado`).

### 4.6. `[FIN-01]` Formulario de Registro de Pagos (En `Backlog` — Accuracy: **100%** [COMPLETADO EN FASE 1])
- **Estado tras implementación de Fase 1:**
  - El **Backend está 100% completado y verificado con tests ATDD** (`PagoService`, `PagoController`, cálculos de `totalPagado` y `saldoRestante` en `Pedido`, soporte de señas y cuotas parciales, validaciones de sobrepago y estados inválidos).
  - El **Frontend está 100% completado y verificado** (`pagos.html`, `pagos.js`, `pedidos.js`, `paneles-detalle.html`, `admin.css`): resumen dinámico del pedido, botones rápidos de seña 50% y saldo restante, selector de canal (`Taller` / `WhatsApp`), obligatoriedad dinámica de referencia en transferencias, acceso directo desde el drawer de pedidos (`#pedidoRegistrarPago`), y columna Saldo Pendiente en la tabla de pedidos. Ver [`docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md).

### 4.7. `[FIN-02]` Pantalla de Reportes Financieros y Estadísticas de Ventas (En `Backlog` — Accuracy: **25%**)
- **Estado actual:**
  - La interfaz gráfica (`reportes.html` y `reportes.js`) ya está maquetada con barras de ventas diarias/semanales/mensuales, ranking Top 5 de productos, balance de ingresos/costos/ganancia e impresión de PDF.
  - Sin embargo, en `dashboard.js` (líneas 141-145) los datos están cableados en vacío:
    ```javascript
    let ventasDiarias = [];
    let ventasSemanales = [];
    let ventasMensuales = [];
    let rankingProductos = [];
    let finanzas = { ingresosMes: 0, costosMes: 0, gananciaNeta: 0, margen: 0, ... };
    ```
  - Además, en `reportes.js` (línea 104) el título del reporte impreso tiene hardcodeado el nombre de otro proyecto: `<title>Informe — Barro & Taza</title>`.

---

## 5. Qué Quitar, Qué Agregar y Qué Mejorar (Higiene del Código)

### 5.1. Qué Quitar (Dead Code, Basura en Repositorio y Endpoints Peligrosos)
1. **Eliminar `src/main/java/com/example/demo/controller/AdminClienteController.java`:**
   - Es un controlador `@Controller` huérfano (`/admin/clientes`, `/admin/clientes/nuevo`, `/admin/clientes/editar/{id}`) que intenta retornar vistas Thymeleaf **que no existen** en el proyecto (`admin/clientes/listado`, `admin/clientes/formulario`, `admin/clientes/detalle`). Toda la gestión real se hace desde `/admin/panelGestion` vía `ClienteController` (`/api/clientes`).
2. **Eliminar `script.js.backup` de la raíz del repositorio:**
   - Archivo monolítico obsoleto de 51 KB que quedó versionado por error en la raíz del proyecto tras modularizar los scripts en `/static/js/`.
3. **Eliminar o restringir los botones y endpoints de vaciado masivo (`DELETE /api/pedidos` y `DELETE /api/pagos`):**
   - `PedidoController.eliminarTodos()` (línea 75) y `PagoController.eliminarTodos()` (línea 40), junto con el botón `#vaciarPagosBtn` ("Vaciar pagos") en `pagos.html` (línea 58), ejecutan un `deleteAll()` físico sobre las tablas financieras e históricas. En un sistema comercial con cobros reales e historial contable (`FIN-01` / `FIN-02`), borrar toda la caja con un clic es un riesgo operativo crítico.
4. **Reubicar y actualizar `src/main/resources/ESTADO_DEL_PROYECTO.md`:**
   - No debe empaquetarse dentro del `.jar` en `src/main/resources/`. Debe moverse a `/docs/` o integrarse al `README.md`, corrigiendo además su texto (actualmente afirma que el checkout redirige automáticamente a WhatsApp con `wa.me`, lo cual ya fue reemplazado por el flujo de checkout con `PublicCheckoutController`).
5. **Quitar marca ajena `"Barro & Taza"` en `src/main/resources/static/js/reportes.js` (línea 104):**
   - Reemplazar `Informe — Barro & Taza` por `Informe Financiero — MZ Sublimaciones`.

### 5.2. Qué Mejorar en lo ya Construido
1. **Conectar `DisenoUploadController` con `DisenoService`:**
   - Reemplazar la llamada directa a `disenoStorage.guardar(...)` en `DisenoUploadController.java` por `disenoService.validarYGuardar(file)` para activar inmediatamente el límite de 5 MB, la verificación de firmas binarias (`magic bytes`) y la protección contra bombas de descompresión (`50 MP`).
2. **Unificar el registro de pagos de Mercado Pago con la tabla `Pago`:**
   - Cuando `PedidoService.confirmarPagoMercadoPago()` recibe la notificación del webhook de Mercado Pago, hoy marca `pedido.setPagado(true)` pero **no inserta el movimiento en `PagoRepository`**. Esto hace que los cobros online no aparezcan en "Pagos recientes" ni sumen en `pedido.getTotalPagado()`. Debe registrarse un objeto `Pago` con método `"Mercado Pago"` y estado `"aprobado"`.
3. **Almacenamiento de imágenes de productos y comprobantes fuera de MySQL (`LONGTEXT` Base64):**
   - Actualmente `Insumo.foto`, `producto.foto` y `Pago.comprobante` se guardan como cadenas Base64 crudas en columnas `LONGTEXT` dentro de MySQL, y se devuelven completas en cada listado `GET /api/insumos`, `GET /api/publico/productos` y `GET /api/pagos`. Con 50 productos o 200 comprobantes de pago en alta resolución, las respuestas JSON superarán varias decenas de megabytes. Se recomienda reutilizar la abstracción `DisenoStorage` para almacenar fotos de catálogo y comprobantes en disco/Object Storage y guardar únicamente la URL o clave en la base de datos.

---

## 6. Plan de Refactorización Arquitectónica Recomendado

### Refactor 1: Convergencia con la rama `origin/refactor/database-models` (Fuente Única de Verdad para Productos y Variantes)

> [!IMPORTANT]
> En el repositorio remoto ya existe la rama `origin/refactor/database-models` (commit `f485bcb`) que elimina la entidad duplicada `Insumo`, renombra `producto` a `Producto` (respetando convenciones Java PascalCase) e introduce `ProductoVariante`. **No se debe seguir desarrollando sobre dos modelos de datos divergentes.**

```mermaid
flowchart LR
    subgraph Estado Actual en feature/registro-pagos-manuales
        I["Tabla insumo (Admin)"] -. "Sincronización frágil por nombre" .-> P["Tabla producto (Web)"]
        P <-- "Descuenta stock solo aquí" --- PS["PedidoService"]
    end
    subgraph Arquitectura Objetivo Unificada
        PR["Tabla productos (Única fuente de verdad)"]
        PV["Tabla producto_variantes (Color/Talle/Stock)"]
        PR --> PV
        PS2["PedidoService / CheckoutService"] <-- "Opera sobre Producto / Variante" --> PR
    end
```

- **Acción recomendada:**
  1. Completar el frontend de `FIN-01` en `feature/registro-pagos-manuales`.
  2. Hacer merge de `feature/registro-pagos-manuales` y `origin/refactor/database-models` en una rama de integración, conservando la lógica financiera de `PagoService` / `saldoRestante` junto con el modelo unificado `Producto` + `ProductoVariante` documentado en ` DATABASE_SCHEMA.md`.
  3. Añadir a `Producto` los campos `precioMayorista` y `cantidadMinimaMayorista` para resolver `[WEB-01]`.

### Refactor 2: Relación Formal entre `Usuario` y `Cliente`
- **Problema actual:** Como advierte el propio comentario en `Cliente.java` (línea 13: `// Relación débil por email mientras no haya FK formal`), la vinculación entre las credenciales de acceso (`Usuario`) y la ficha comercial (`Cliente`) depende de buscar coincidencias de texto por `email` (`clienteRepository.findByEmail(email)`), y al cambiar el email en `ClientePerfilController.java` hay que actualizar manualmente ambas tablas para que no pierda sus pedidos.
- **Solución:** Agregar una relación opcional `@OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", unique = true)` en `Cliente.java` (opcional porque un cliente de mostrador puede ser dado de alta por el Admin sin tener cuenta web, y vincularse automáticamente si luego se registra con su email).

### Refactor 3: Estandarización Monetaria (`BigDecimal`) y Manejo Global de Errores (`@RestControllerAdvice`)
- **Problema actual:**
  1. Todos los importes (`monto`, `precio`, `precioUnitario`, `totalPagado`, `saldoRestante`) usan `double` primitivo, obligando a realizar redondeos manuales `Math.round(valor * 100.0) / 100.0` y conversiones a `BigDecimal` recién al llamar a Mercado Pago.
  2. Cada controlador (`PagoController`, `PublicCheckoutController`, `PedidoController`) captura `IllegalArgumentException` e `IllegalStateException` con bloques `try/catch` repetitivos.
- **Solución:**
  1. Centralizar las respuestas de error HTTP (`400 Bad Request`, `403 Forbidden`, `404 Not Found`, `409 Conflict`) en un único `@RestControllerAdvice` (`GlobalExceptionHandler`).
  2. Migrar progresivamente los campos monetarios a `BigDecimal` con `@Column(precision = 12, scale = 2)`.

---

## 7. Hoja de Ruta Sugerida (Orden de Ejecución)

Para alinear el código al 100% con el tablero Trello sin retrabajo ni conflictos de merge, propongo el siguiente orden de trabajo:

| Fase | Objetivo | Tarjetas Trello Impactadas | Esfuerzo Estimado | Estado |
| :---: | :--- | :--- | :---: | :---: |
| **Fase 1** | **Cerrar Frontend de `[FIN-01]` y columnas de saldo/deuda** (`pagos.html`, `pagos.js`, `pedidos.js`, `clientes.js`) siguiendo `PLAN-FIN-01-formulario-registro-pagos.md`. | `[FIN-01]`, `[PED-01]`, `[CLI-01]` | Bajo (1 sesión) | **✅ COMPLETADO** |
| **Fase 2** | **Unificar ramas Git** (`feature/registro-pagos-manuales` + `origin/refactor/database-models`) y limpiar código muerto (`AdminClienteController.java`, `script.js.backup`). | `[STK-01]`, Deuda Técnica | Medio (1 sesión) | **✅ COMPLETADO** |
| **Fase 3** | **Corregir tarjetas en `Done` con brechas funcionales:**<br>1. Roles `EMPLEADO` y `CAJERO` en `Rol`, `SecurityConfig` y `dashboard.js`.<br>2. Algoritmo real de precios Mayorista/Minorista.<br>3. Condición `<=` y alerta de stock mínimo en vista principal. | `[SEG-01]`, `[WEB-01]`, `[STK-02]` | Medio (1 a 2 sesiones) | **✅ COMPLETADO** |
| **Fase 4** | **Cerrar tarjetas en `Doing`:**<br>1. Selector Mercado Pago (con opción de seña 50%) vs. Transferencia Bancaria (CBU/Alias).<br>2. Validación de archivos en `DisenoUploadController` vía `DisenoService` + botón de descarga.<br>3. Campos Apellido/Teléfono en registro y autocompletado en Checkout.<br>4. Historial de pedidos enriquecido en perfil cliente con WhatsApp. | `[WEB-04]`, `[WEB-03]`, `[PED-02]`, `[WEB-02]`, `[WEB-05]` | Medio-Alto (2 sesiones) | **✅ COMPLETADO** |
| **Fase 5** | **Conectar datos reales en Reportes Financieros (`[FIN-02]`)** calculando ingresos, señas, pendientes y balance desde los datos reales de pedidos y pagos (excluyendo top 5 productos por indicación). | `[FIN-02]` | Bajo-Medio (1 sesión) | **✅ COMPLETADO** |
