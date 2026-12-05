# Guía de Requisitos Legales, Políticas y Estructura del Footer — MZ Sublimaciones

> **Aviso importante:** Este documento es una guía técnica y funcional adaptada a la arquitectura y modelo de negocio de **MZ Sublimaciones** (Resistencia, Chaco, Argentina). Sirve como especificación para implementar las secciones legales del sistema, pero no reemplaza la revisión final de un profesional legal o contable.

---

## 1. Diagnóstico Actual del Sistema

A partir del análisis del código fuente de **MZ Sublimaciones**, el sistema realiza las siguientes operaciones con impacto legal y comercial:

1. **Recolección de datos personales:**
   * Registro de cuentas (`src/main/resources/templates/componentes/modal-autenticacion.html`): Nombre, Apellido, Teléfono (WhatsApp), Email y Contraseña.
   * Checkout de pedidos (`src/main/resources/templates/componentes/modal-checkout.html`): Nombre completo, WhatsApp, forma de entrega y dirección postal (en caso de envío a domicilio).
2. **Comercio electrónico y cobros online:**
   * Pagos integrados vía **Mercado Pago** (con webhooks) y **Transferencia Bancaria** (CBU/Alias).
   * Modalidad de pago de **50% Seña** o **100% Total**.
3. **Tres tipos de productos con distinto tratamiento legal:**
   * **Productos estándar en stock:** Prendas lisas (`/catalogo-basicos`), tazas/rígidos sin estampa (`/catalogo-tazas`) y diseños físicos listos (`/catalogo-disenos-listos`).
   * **Productos personalizados a medida:** El cliente sube su propio archivo en el editor (`/editor`, `DisenoUploadController`) y se estampa a pedido.
   * **Productos digitales descargables:** Packs digitales PDF/imágenes que el cliente descarga desde `/perfil` (`ClientePackDescargaController`).
4. **Estado actual del Footer (`src/main/resources/templates/componentes/pie-pagina.html`):**
   * Actualmente solo muestra el copyright (`© MZ Sublimaciones — Resistencia, Chaco, Argentina`) y una frase de marca. No posee enlaces a políticas legales, botón de arrepentimiento ni canales de contacto fuera de la página de inicio.

---

## 2. Elementos OBLIGATORIOS (Normativa Argentina para E-Commerce)

Esta sección agrupa los elementos exigidos por la legislación argentina para sitios web que recolectan datos personales y venden productos o servicios por internet.

### 2.1. Política de Privacidad (`/privacidad`)
* **Marco normativo:** Ley N.º 25.326 de Protección de Datos Personales y Disposición 10/2008 de la DNPDP (actual **AAIP** — Agencia de Acceso a la Información Pública).
* **Por qué es obligatoria en tu sistema:** Guardás datos identificatorios y de contacto de usuarios registrados y compradores en base de datos, además de los archivos gráficos que suben al servidor.
* **Qué debe informar sí o sí:**
  1. **Responsable del tratamiento:** Nombre del titular o razón social, CUIT, domicilio (`Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina`) y correo/canal de contacto.
  2. **Datos recolectados:** Nombre, apellido, email, teléfono/WhatsApp, dirección de entrega, historial de pedidos y archivos subidos al editor.
  3. **Aclaración sobre datos financieros:** Explicitar que **MZ Sublimaciones no almacena datos de tarjetas de crédito ni débito**, ya que los pagos online son procesados íntegramente por **Mercado Pago**.
  4. **Finalidad:** Gestión de cuentas, producción y entrega de pedidos, envío de notificaciones sobre el estado de la compra y facturación.
  5. **Confidencialidad y terceros:** Aclarar que los datos no se venden ni ceden a terceros, salvo proveedores indispensables para completar la operación (pasarela de pago, servicio de correo/mensajería).
  6. **Derechos ARCO (Acceso, Rectificación, Actualización y Supresión):** Canal mediante el cual el cliente puede pedir modificar o dar de baja su cuenta y sus datos.
  7. **Cláusula obligatoria de la AAIP (texto legal estándar en Argentina):**
     > *"El titular de los datos personales tiene la facultad de ejercer el derecho de acceso a los mismos en forma gratuita a intervalos no inferiores a seis meses, salvo que se acredite un interés legítimo al efecto conforme lo establecido en el artículo 14, inciso 3 de la Ley Nº 25.326. La AGENCIA DE ACCESO A LA INFORMACIÓN PÚBLICA, en su carácter de Órgano de Control de la Ley Nº 25.326, tiene la atribución de atender las denuncias y reclamos que interpongan quienes resulten afectados en sus derechos por incumplimiento de las normas vigentes en materia de protección de datos personales."*

---

### 2.2. Términos y Condiciones de Uso y Compra (`/terminos`)
* **Marco normativo:** Ley N.º 24.240 de Defensa del Consumidor y Código Civil y Comercial de la Nación (Arts. 1104 a 1116 — Contratos celebrados a distancia y por medios electrónicos).
* **Por qué es obligatorio/crítico en tu sistema:** Es el contrato que regula las compras, las señas del 50%, los tiempos del taller y, sobre todo, te protege frente a reclamos sobre productos personalizados o archivos digitales ya descargados.
* **Cláusulas clave que debe incluir para MZ Sublimaciones:**
  1. **Alcance y aceptación:** Condiciones para navegar, registrarse y comprar en la plataforma.
  2. **Precios y stock:** Moneda (Pesos Argentinos - ARS), vigencia de precios y disponibilidad de insumos.
  3. **Política de Pagos y Señas (50% / 100%):**
     * Explicar cómo funciona la reserva con **50% de seña** (que da inicio a la producción en taller) y cuándo debe abonarse el **50% restante** (antes del retiro o despacho).
     * Qué ocurre si un pedido con transferencia queda pendiente de comprobante o si un pedido terminado no es retirado pasado determinado plazo (ej. 30/60 días).
  4. **Particularidades técnicas de la Sublimación (Tolerancia de color y medidas):**
     * Aclarar que la vista previa del `/editor` es una referencia digital en pantalla (RGB) y que en el proceso físico de sublimación térmica pueden existir leves variaciones de tonalidad o escala milimétrica según el sustrato (tela o cerámica).
  5. **Propiedad intelectual de los diseños subidos por el cliente:**
     * Declaración de que el usuario cuenta con los derechos o autorización para estampar las imágenes, fotografías, marcas o logos que sube al sistema, eximiendo a MZ Sublimaciones de responsabilidad por reclamos de terceros.
     * Derecho del taller a rechazar pedidos con contenido ilegal o que infrinja normativas vigentes.
  6. **Formas de entrega:**
     * **Retiro por local (Resistencia):** Dirección, horarios y requisitos para retirar.
     * **Envío a domicilio:** Aclarar si el costo de envío corre por cuenta del comprador y que los tiempos de tránsito dependen del correo/transporte una vez despachado.
     * **Entrega digital:** Habilitación de descarga en la sección *Mi Perfil* una vez acreditado el 100% del pago.
  7. **Política de Cambios, Devoluciones y Excepciones Legales (Muy importante):**
     * **Productos estándar (Básicos lisos, tazas sin personalizar, diseños de stock):** Qué plazo hay para cambios de talle o devolución (con prenda sin uso y en perfecto estado).
     * **Excepción legal para Productos Personalizados (Art. 1116 inc. a del Código Civil y Comercial):** Los productos confeccionados a pedido o claramente personalizados con el diseño del cliente **no admiten devolución ni cancelación por arrepentimiento una vez iniciada la producción**, salvo falla de fabricación o error del taller.
     * **Excepción legal para Packs Digitales (Art. 1116 inc. c del Código Civil y Comercial):** Los archivos digitales descargables **no admiten devolución ni reembolso** una vez habilitada o efectuada la descarga.

---

### 2.3. Botón de Arrepentimiento (`/arrepentimiento`)
* **Marco normativo:** Resolución 424/2020 de la Secretaría de Comercio Interior y Art. 34 de la Ley 24.240 / Art. 1110 del Código Civil y Comercial.
* **Qué exige la norma:** Todo sitio de comercio electrónico en Argentina debe tener un enlace visible con la leyenda **"Botón de arrepentimiento"** que permita al consumidor solicitar la revocación de su compra dentro de los **10 días corridos** desde la compra o recepción del producto, sin necesidad de registrarse para pedirlo.
* **Cómo aplicarlo en MZ Sublimaciones:**
  * Colocar el enlace `"Botón de arrepentimiento"` en el footer.
  * Al hacer clic, llevar a una página simple (`/arrepentimiento`) con un formulario corto (Nombre, Número de Pedido, WhatsApp/Email y motivo opcional) o canal directo que registre la solicitud, e informar en esa misma pantalla que el derecho aplica dentro de los 10 días corridos con las excepciones del Art. 1116 del Código Civil y Comercial (productos personalizados a medida ya producidos y contenidos digitales descargados).

---

### 2.4. Enlace a Defensa de las y los Consumidores
* **Qué es:** Un texto/enlace informativo en el footer que redirige al organismo oficial para reclamos de consumidores.
* **Formato habitual en el footer:**
  * *"Defensa de las y los consumidores. Para reclamos ingresá [aquí](https://autogestion.produccion.gob.ar/consumidores)"* (o enlace a `https://www.argentina.gob.ar/produccion/defensadelconsumidor`).

---

### 2.5. Formulario 960/D — Data Fiscal (AFIP / ARCA)
* **Cuándo es obligatorio:** Si el emprendimiento se encuentra formalmente inscripto (Monotributo o Responsable Inscripto) y realiza operaciones comerciales a través de la web.
* **Cómo funciona:** Se genera desde el portal de AFIP/ARCA el código QR de **Data Fiscal** y se coloca la imagen pequeña con el hipervínculo oficial en el footer del sitio.

---

## 3. Elementos OBLIGATORIOS / RECOMENDADOS en Pantallas del Sistema (UI Touchpoints)

Además de existir como páginas independientes accesibles desde el footer, los textos legales deben vincularse en los puntos donde el usuario entrega datos o confirma un pago:

| Ubicación en el Sistema | Archivo en el Proyecto | Qué se debe agregar | Nivel |
| :--- | :--- | :--- | :--- |
| **Pie de página global** | `src/main/resources/templates/componentes/pie-pagina.html` | Enlaces a `/terminos`, `/privacidad`, `/arrepentimiento` y Defensa del Consumidor. | **Obligatorio** |
| **Modal de Registro** | `src/main/resources/templates/componentes/modal-autenticacion.html` | Texto debajo del botón *"Crear cuenta"* (o checkbox): *"Al registrarte, aceptás nuestros Términos y Condiciones y la Política de Privacidad"*. | **Obligatorio** |
| **Modal de Checkout** | `src/main/resources/templates/componentes/modal-checkout.html` | Aviso breve antes de *"Confirmar pedido"*: *"Al confirmar el pedido aceptás los Términos y Condiciones (incluyendo políticas de seña y productos personalizados)"*. | **Obligatorio** |
| **Editor de Diseño** | `src/main/resources/templates/tienda/editor-diseno.html` | Nota breve o tooltip al subir imagen: *"Asegurate de tener derechos sobre la imagen. Los colores impresos pueden variar levemente respecto a la pantalla"*. | **Recomendado** |
| **Panel de Administración** | `src/main/resources/templates/admin/**` | **Ninguno.** Al ser un módulo interno de gestión del taller, no requiere enlaces legales públicos. | **No aplica** |

---

## 4. Elementos OPCIONALES (Experiencia de Usuario, Confianza y SEO)

Estos puntos no son exigidos por ley, pero son estándar en tiendas online porque reducen consultas repetitivas por WhatsApp y aumentan la conversión de ventas.

### 4.1. Preguntas Frecuentes / Guía de Compra (`/preguntas-frecuentes`)
Ideal para responder de antemano las dudas típicas de sublimación:
* **Calidad de archivos:** Qué formato conviene subir al editor (PNG con fondo transparente, resolución recomendada).
* **Tiempos de producción:** Cuánto demora el taller en tener listo un pedido personalizado vs. un básico en stock.
* **Tabla de talles y medidas:** Cómo medir una remera para elegir el talle correcto (reduce reclamos por talle en personalizados).
* **Cuidado de las prendas:** Lavar con agua fría, no planchar directo sobre la estampa, no usar blanqueador.

### 4.2. Aviso de Cookies (Banner)
* **¿Cuándo NO hace falta poner un banner molesto?**
  * Actualmente el sistema solo utiliza almacenamiento/cookies estrictamente técnicas y funcionales (mantener la sesión iniciada, guardar el carrito local y recordar el tema claro/oscuro en `tema.js`). Con mencionar este uso técnico dentro de la **Política de Privacidad** es suficiente en Argentina.
* **¿Cuándo SÍ conviene agregar un banner de consentimiento?**
  * Solo si en el futuro integrás herramientas de rastreo publicitario o analítica de terceros (como Meta Pixel, Google Ads o Google Analytics) o si vendés a usuarios de la Unión Europea (GDPR).

### 4.3. Columnas de Navegación y Contacto en el Footer
Hoy los botones de WhatsApp, Instagram y la dirección del taller están solo en la página de inicio (`inicio.html`). Agregarlos en el footer (`pie-pagina.html`) permite que un cliente que está en `/carrito` o `/catalogo-personalizado` pueda abrir el WhatsApp del taller con un clic si tiene una duda antes de pagar:
* **Columna 1 — Marca y Taller:** Logo, eslogan, dirección (`Pje. Vélez Sarsfield 1352, Resistencia, Chaco`) y horario de atención.
* **Columna 2 — Tienda:** Enlaces a *Personalizar* (`/catalogo-personalizado`), *Básicos* (`/catalogo-basicos`), *Tazas* (`/catalogo-tazas`) y *Diseños listos* (`/catalogo-disenos-listos`).
* **Columna 3 — Legales y Ayuda:** *Términos y Condiciones*, *Política de Privacidad*, *Preguntas Frecuentes*, *Botón de Arrepentimiento* y *Defensa del Consumidor*.
* **Columna 4 — Contacto directo:** Enlace a WhatsApp (`wa.me/5493624941616`) e Instagram (`@sublimacionmz`).

---

## 5. Resumen de Rutas (Endpoints) Sugeridos para Cuando se Implemente

Cuando decidas llevar esto a código, la arquitectura sugerida dentro de Spring Boot + Thymeleaf es:

| Ruta (`GET`) | Vista Thymeleaf sugerida | Prioridad | Propósito |
| :--- | :--- | :--- | :--- |
| `/terminos` | `templates/tienda/legal/terminos.html` | **Alta (Obligatorio)** | Términos y condiciones de compra, señas, envíos y personalizados. |
| `/privacidad` | `templates/tienda/legal/privacidad.html` | **Alta (Obligatorio)** | Tratamiento de datos personales (Ley 25.326) y cláusula AAIP. |
| `/arrepentimiento` | `templates/tienda/legal/arrepentimiento.html` | **Alta (Obligatorio)** | Canal de revocación de compra dentro de los 10 días (Res. 424/2020). |
| `/preguntas-frecuentes` | `templates/tienda/legal/preguntas-frecuentes.html` | **Media (Opcional)** | Guía de archivos para el editor, cuidados de lavado, talles y plazos. |

---

## 6. Checklist de Datos que Debés Tener a Mano para Completar los Textos

Antes de redactar el texto definitivo de las páginas legales, asegurate de definir estos 6 puntos de tu negocio:

- [ ] **Titular / Razón Social y CUIT:** (Ej. *Alexis Marangoni — CUIT XX-XXXXXXXX-X*).
- [ ] **Email oficial de contacto/legales:** (Ej. *contacto@mzsublimaciones.com* o el correo que uses para el taller).
- [ ] **Domicilio comercial:** *Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina*.
- [ ] **Plazo estándar de producción en taller:** (Ej. *2 a 5 días hábiles desde la acreditación de la seña*).
- [ ] **Plazo máximo de guarda de pedidos terminados:** (Ej. *30 días corridos desde el aviso de que el pedido está listo para retirar*).
- [ ] **Plazo de cambio para productos estándar (sin personalizar):** (Ej. *10 a 15 días desde la entrega, con la prenda sin uso*).
