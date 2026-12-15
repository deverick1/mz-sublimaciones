# AGENTS.md — Estándar de Arquitectura Spring Boot MVC (Monolito en Capas)

> **Rol normativo:** Este documento actúa como especificación arquitectónica vinculante para cualquier agente de IA o desarrollador que opere sobre este repositorio. Todas las reglas marcadas como **OBLIGATORIO** o **PROHIBIDO** son de cumplimiento estricto y no admiten excepciones tácitas.

---

## 1. Estructura de Paquetes Estándar

Todo el código fuente de producción DEBE ubicarse bajo el paquete base `com.empresa.proyecto` (sustituir por el paquete raíz real del proyecto) siguiendo estrictamente esta taxonomía:

```text
src/main/java/com/empresa/proyecto/
├── ProyectoApplication.java          # ÚNICA clase permitida en el paquete raíz
├── config/                           # Clases @Configuration (Security, WebMvc, JPA Auditing, OpenAPI, Beans)
├── controller/                       # Capa de entrada HTTP: @RestController (API) y/o @Controller (vistas MVC)
├── dto/
│   ├── request/                      # DTOs de entrada (comandos, payloads, formularios + Bean Validation)
│   └── response/                     # DTOs de salida (proyecciones seguras para API o vistas)
├── exception/                        # Jerarquía de excepciones de dominio y manejador global (@RestControllerAdvice / @ControllerAdvice)
├── mapper/                           # Conversores dedicados Entity <-> DTO (MapStruct o @Component puros)
├── model/                            # Modelo de persistencia JPA (@Entity, @Embeddable, @MappedSuperclass, enums de dominio)
├── repository/                       # Interfaces de acceso a datos Spring Data JPA (JpaRepository)
└── service/
    ├── impl/                         # Implementaciones concretas (@Service) de los casos de uso y lógica de negocio
    └── *.java                        # Interfaces de servicio (contratos públicos de negocio)
```

### Decisiones arquitectónicas obligatorias de estructura
- **Capa `service` basada en Interfaces + `service.impl`:**
  - **OBLIGATORIO:** Todo servicio de negocio DEBE definir su contrato como interfaz en `service` (ej. `PedidoService`) y su implementación concreta anotada con `@Service` en `service.impl` (ej. `PedidoServiceImpl`).
  - Los consumidores (`controller` u otros servicios) DEBEN inyectar siempre la **interfaz**, NUNCA `*ServiceImpl`.
- **Unicidad del paquete de persistencia (`model`):**
  - **OBLIGATORIO:** Usar exclusivamente `model` para entidades JPA, `@Embeddable` y `enum` propios del dominio. **PROHIBIDO** crear un paquete `entity` paralelo que duplique o fragmente el dominio.
- **Espejo en pruebas (`src/test/java`):**
  - Toda clase de test DEBE ubicarse en el mismo paquete espejo bajo `src/test/java/com/empresa/proyecto/...` correspondiente a la clase que prueba.

---

## 2. Responsabilidades por Capa y Flujo de Dependencias

### Flujo de dependencias permitido (estrictamente unidireccional)

```text
HTTP / Vista
     │
     ▼
Controller ──► Service (Interfaz) ──► ServiceImpl ──► Repository ──► Entity (BD)
     │                                    │
     └──► DTO (Request / Response) ◄──────┼──► Mapper
                                          └──► Exception (RuntimeException)
```

### Matriz de dependencias permitidas entre paquetes

| Paquete origen | Puede importar / depender de | PROHIBIDO importar / depender de |
| :--- | :--- | :--- |
| `controller` | `service` (interfaces), `dto.request`, `dto.response` | `repository`, `service.impl`, `model`, `mapper` |
| `service` (interfaces) | `dto.request`, `dto.response`, tipos Java/Spring (`Page`, `Pageable`) | `controller`, `repository`, `service.impl`, `jakarta.servlet.*` |
| `service.impl` | `service` (interfaces), `repository`, `model`, `dto.*`, `mapper`, `exception` | `controller`, `jakarta.servlet.*`, `ResponseEntity`, `org.springframework.ui.Model` |
| `repository` | `model` (y proyecciones explícitas solo para consultas read-only justificadas) | `controller`, `service`, `service.impl`, `mapper`, `exception` |
| `model` | Solo anotaciones JPA/Java estándar y otros tipos de `model` | Cualquier otra capa (`controller`, `service`, `repository`, `dto`, `mapper`, `config`) |
| `dto.*` | Solo tipos Java, otros DTOs, enums de contrato y `jakarta.validation.*` | `controller`, `service`, `repository`, `model`, `jakarta.persistence.*` |
| `mapper` | `model`, `dto.request`, `dto.response` | `controller`, `service`, `repository`, `exception` |
| `exception` | `dto.response` (para respuestas de error / `ProblemDetail`), Spring Web | `repository`, `model`, `service.impl` |
| `config` | Clases de infraestructura, `security`, propiedades (`@ConfigurationProperties`) | Lógica de negocio en `service.impl` o endpoints |

### Reglas operativas por capa (Qué HACER y Qué EVITAR)

#### `controller` — Capa Web (Adaptador HTTP / MVC)
- **HACER:**
  - Validar payloads de entrada con `@Valid` / `@Validated`.
  - Delegar inmediatamente la operación a la interfaz `*Service`.
  - En REST (`@RestController`): devolver `ResponseEntity<*ResponseDTO>` con códigos HTTP semánticos (`200 OK`, `201 Created`, `204 No Content`).
  - En MVC (`@Controller`): poblar `Model` exclusivamente con `*ResponseDTO` / `*RequestDTO` y retornar el nombre de la vista o redirección (`redirect:/...`).
- **EVITAR / PROHIBIDO:**
  - Inyectar o invocar cualquier `*Repository` o `*ServiceImpl`.
  - Recibir o devolver entidades `@Entity` (`@RequestBody`, `@ModelAttribute` sobre entidades persistidas o retornos directos).
  - Colocar lógica de negocio, validaciones de dominio, cálculos o anotaciones `@Transactional`.
  - Escribir bloques `try/catch` para convertir excepciones en respuestas HTTP (delegar siempre en `GlobalExceptionHandler`).

#### `service` y `service.impl` — Capa de Negocio y Transacciones
- **HACER:**
  - Centralizar todas las reglas de negocio, invariantes de dominio y orquestación entre repositorios o servicios.
  - Gestionar límites transaccionales aquí: usar `@Transactional(readOnly = true)` a nivel de clase (o en lecturas) y `@Transactional` explícito en métodos de escritura.
  - Usar **exclusivamente inyección por constructor** (`private final ...`).
  - Lanzar excepciones de dominio personalizadas (`*Exception` que extiendan `RuntimeException`) cuando se incumpla una regla o no exista un recurso.
  - Delegar la conversión `Entity <-> DTO` en `*Mapper`.
- **EVITAR / PROHIBIDO:**
  - Acoplar servicios a artefactos HTTP (`HttpServletRequest`, `HttpSession`, `ResponseEntity`, `Model`, `RedirectAttributes`).
  - Devolver `null` para indicar ausencia de un recurso en casos de uso donde debe lanzarse `ResourceNotFoundException`.
  - Crear dependencias circulares entre servicios (extraer un servicio de dominio compartido si dos servicios se necesitan mutuamente).

#### `repository` — Capa de Acceso a Datos
- **HACER:**
  - Extender `JpaRepository<Entidad, ID>`.
  - Devolver `Optional<Entidad>` en búsquedas por clave/criterio único y `Page<Entidad>` o `Slice<Entidad>` en listados paginados.
  - Prevenir el problema N+1 usando `@EntityGraph` o consultas JPQL con `JOIN FETCH` cuando corresponda.
- **EVITAR / PROHIBIDO:**
  - Contener lógica de negocio, validaciones de flujo o llamadas a servicios.
  - Exponer consultas `findAll()` sin paginación en entidades de crecimiento ilimitado.

#### `model` — Modelo de Persistencia JPA
- **HACER:**
  - Definir relaciones `@ManyToOne` y `@OneToOne` explícitamente con `fetch = FetchType.LAZY` (las colecciones ya son `LAZY` por defecto; no cambiarlas a `EAGER`).
  - Si se usa Lombok, utilizar `@Getter` y `@Setter` (evitando `@Data`) y excluir relaciones `LAZY` de `toString()`, `equals()` y `hashCode()` para prevenir `LazyInitializationException` y recursión infinita.
- **EVITAR / PROHIBIDO:**
  - Exponer entidades en firmas de controladores o serializarlas directamente a JSON.
  - Incluir anotaciones de presentación/HTTP o dependencias hacia capas superiores.

#### `dto` (`dto.request` y `dto.response`) — Contratos de Entrada y Salida
- **HACER:**
  - Preferir Java `record` para DTOs inmutables (en REST y respuestas MVC). Usar clase mutable con constructor sin argumentos únicamente cuando un formulario MVC (ej. Thymeleaf `th:object`) requiera data-binding mutable.
  - Declarar todas las validaciones estructurales (`@NotNull`, `@NotBlank`, `@Size`, `@Positive`, `@Email`, `@Pattern`) en `*RequestDTO`.
- **EVITAR / PROHIBIDO:**
  - Reutilizar el mismo DTO para creación, actualización y respuesta cuando sus contratos difieran.
  - Anotar DTOs con `@Entity`, `@Table` o incluir lógica de negocio.

#### `mapper` — Conversión Entity <-> DTO
- **HACER:**
  - Implementar conversiones puras, sin estado y determinísticas mediante MapStruct (`@Mapper(componentModel = "spring")`) o componentes `@Component` dedicados.
- **EVITAR / PROHIBIDO:**
  - Inyectar repositorios o servicios dentro de un `*Mapper`, o ejecutar consultas a base de datos durante el mapeo.

#### `exception` — Excepciones de Dominio y Manejo Global
- **HACER:**
  - Hacer que las excepciones de negocio hereden de `RuntimeException` para garantizar el rollback automático de `@Transactional`.
  - Centralizar el mapeo de excepciones a respuestas estandarizadas (`ProblemDetail` RFC 7807/9457 o `ErrorResponseDTO` para REST; vistas de error para MVC) en `GlobalExceptionHandler` (`@RestControllerAdvice` / `@ControllerAdvice`).
- **EVITAR / PROHIBIDO:**
  - Exponer stack traces, nombres de tablas, queries SQL o mensajes internos de excepciones al cliente final.
  - Capturar excepciones de forma silenciosa (`catch (Exception e) {}`).

#### `config` — Infraestructura y Configuración de Spring
- **HACER:**
  - Agrupar configuraciones por preocupación técnica (`SecurityConfig`, `WebMvcConfig`, `JpaAuditingConfig`, `OpenApiConfig`).
  - Externalizar secretos, URLs y parámetros mediante `@ConfigurationProperties` y variables de entorno.
- **EVITAR / PROHIBIDO:**
  - Hardcodear credenciales, tokens o claves en el código fuente.
  - Colocar lógica de negocio o endpoints dentro de clases `@Configuration`.

### Prohibiciones críticas globales (Cero tolerancia)
1. **PROHIBIDO** inyectar o llamar a un `*Repository` desde un `*Controller`.
2. **PROHIBIDO** exponer entidades JPA (`@Entity`) directa o indirectamente en endpoints REST o vistas MVC; usar **SIEMPRE** DTOs.
3. **PROHIBIDO** escribir lógica de negocio en `*Controller`, `*Repository` o `*Mapper`.
4. **PROHIBIDO** usar inyección por campo (`@Autowired` en atributos); usar **SIEMPRE** inyección por constructor.

---

## 3. Regla Estricta de Ubicación de Archivos

**MANDATO IMPERATIVO:** Toda `class`, `interface`, `record` o `enum` creada en el proyecto DEBE ubicarse obligatoriamente en el paquete exacto que corresponde a su responsabilidad arquitectónica.

- **PROHIBIDO** crear clases, interfaces, records o enums sueltos en el paquete raíz `com.empresa.proyecto` (reservado exclusivamente para `*Application.java`).
- **PROHIBIDO** mezclar responsabilidades dentro de un mismo paquete (ej.: DTOs dentro de `controller`, mappers dentro de `service`, excepciones dentro de `model`, o lógica de negocio dentro de `config`).
- **PROHIBIDO** crear paquetes cajón de sastre (`util`, `common`, `misc`, `helpers`) para evadir la ubicación en la capa correspondiente.

### Tabla obligatoria de ubicación

| Qué estás creando | Paquete destino obligatorio |
| :--- | :--- |
| Clase principal Spring Boot (`@SpringBootApplication`) | `com.empresa.proyecto` |
| Controlador REST (`@RestController`) o MVC (`@Controller`) | `com.empresa.proyecto.controller` |
| Interfaz de contrato de servicio | `com.empresa.proyecto.service` |
| Implementación de servicio (`@Service`) | `com.empresa.proyecto.service.impl` |
| Repositorio Spring Data JPA (`JpaRepository`) | `com.empresa.proyecto.repository` |
| Entidad JPA (`@Entity`), `@Embeddable`, `@MappedSuperclass`, `enum` de dominio | `com.empresa.proyecto.model` |
| DTO de entrada (payload API o formulario MVC) | `com.empresa.proyecto.dto.request` |
| DTO de salida (respuesta API o modelo de vista) | `com.empresa.proyecto.dto.response` |
| Conversor `Entity <-> DTO` | `com.empresa.proyecto.mapper` |
| Excepción personalizada o `@RestControllerAdvice` / `@ControllerAdvice` | `com.empresa.proyecto.exception` |
| Clase de configuración Spring (`@Configuration`) | `com.empresa.proyecto.config` |

---

## 4. Convenciones de Nomenclatura

Todos los tipos Java DEBEN seguir `PascalCase` y respetar estrictamente los siguientes sufijos obligatorios:

| Capa / Artefacto | Paquete | Sufijo obligatorio | Ejemplos válidos | Ejemplos inválidos |
| :--- | :--- | :--- | :--- | :--- |
| Controlador | `controller` | `*Controller` | `PedidoController`, `ClienteController` | `PedidoEndpoint`, `ClientesCtrl` |
| Interfaz de Servicio | `service` | `*Service` | `PedidoService`, `ClienteService` | `IPedidoService`, `PedidoManager` |
| Implementación de Servicio | `service.impl` | `*ServiceImpl` | `PedidoServiceImpl`, `ClienteServiceImpl` | `PedidoServiceBean`, `PedidoLogic` |
| Repositorio | `repository` | `*Repository` | `PedidoRepository`, `ClienteRepository` | `PedidoDao`, `ClienteRepo` |
| Entidad JPA | `model` | *(sin sufijo; sustantivo singular)* | `Pedido`, `Cliente`, `Producto` | `Pedidos`, `PedidoEntity`, `ProductoModel` |
| DTO de Entrada | `dto.request` | `*RequestDTO` | `CrearPedidoRequestDTO`, `ClienteRequestDTO` | `PedidoInput`, `ClienteForm` |
| DTO de Salida | `dto.response` | `*ResponseDTO` | `PedidoResponseDTO`, `ClienteDetalleResponseDTO` | `PedidoOut`, `ClienteView` |
| Mapper | `mapper` | `*Mapper` | `PedidoMapper`, `ClienteMapper` | `PedidoConverter`, `ClienteTransform` |
| Excepción de dominio | `exception` | `*Exception` | `ResourceNotFoundException`, `StockInsuficienteException` | `NotFoundError`, `InvalidStock` |
| Manejador Global de Errores | `exception` | `GlobalExceptionHandler` | `GlobalExceptionHandler` | `ErrorAdvice`, `ExceptionController` |
| Configuración Spring | `config` | `*Config` | `SecurityConfig`, `WebMvcConfig`, `JpaAuditingConfig` | `AppConfiguration`, `SecSettings` |

---

## 5. Checklist de Verificación Rápida para el Agente

Antes de entregar o dar por terminada cualquier tarea, el agente DEBE verificar cada punto y corregir cualquier desviación encontrada:

- [ ] **Ubicación exacta:** ¿Cada `class`, `interface`, `record` y `enum` creado/modificado reside en su paquete obligatorio y el paquete raíz contiene únicamente `*Application.java`?
- [ ] **Flujo de dependencias:** ¿Se respeta estrictamente `Controller -> Service (interfaz) -> ServiceImpl -> Repository -> Entity` sin dependencias inversas ni saltos de capa?
- [ ] **Controladores limpios:** ¿Ningún `*Controller` inyecta `*Repository` ni `*ServiceImpl`, ni contiene lógica de negocio ni `@Transactional`?
- [ ] **Frontera estricta con DTOs:** ¿Todas las entradas usan `*RequestDTO` (con `@Valid` cuando corresponda) y todas las salidas usan `*ResponseDTO`, sin exponer nunca una `@Entity`?
- [ ] **Transacciones y negocio en `service.impl`:** ¿Toda regla de negocio y `@Transactional` (`readOnly = true` en lecturas) reside exclusivamente en `service.impl`?
- [ ] **Higiene de JPA y Mapper:** ¿Las relaciones `@ManyToOne`/`@OneToOne` son `FetchType.LAZY`, se evitó `@Data` en entidades, y el `*Mapper` está libre de repositorios y lógica de negocio?
- [ ] **Manejo centralizado de excepciones:** ¿Las reglas fallidas lanzan `*Exception` (`RuntimeException`) y se traducen únicamente en `exception/GlobalExceptionHandler` sin exponer detalles internos?
- [ ] **Nomenclatura e inyección:** ¿Todos los archivos cumplen los sufijos obligatorios y utilizan inyección de dependencias por constructor?
