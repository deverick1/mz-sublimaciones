# AGENTS.md — Directrices para Agentes de IA en MZ Sublimaciones

Bienvenido al repositorio de **MZ Sublimaciones**. Este documento sirve como guía operacional, mapa de rutas y estándares de ingeniería para cualquier agente autónomo o asistente de programación que interactúe con este proyecto.

---

## 1. Estructura del Proyecto y Rutas de Documentación

| Directorio | Propósito |
| :--- | :--- |
| `docs/requirements/<module-slug>/` | **Especificaciones BDD/ATDD y Planes de Módulo.** Cada tarjeta o módulo funcional cuenta con su carpeta dedicada conteniendo: `requirement.md`, `atdd.md`, `implementation-plan.md`, `walkthrough.md`. |
| `docs/adr/` | Decisiones de Arquitectura de Software (Architecture Decision Records). |
| `docs/api/` | Contratos de API RESTful y especificaciones OpenAPI/Swagger. |
| `docs/testing/` | Estrategias de testing, matrices de cobertura y reportes de QA. |
| `src/main/java/com/analista/mzsublimaciones/` | Código fuente de producción Spring Boot (Model, Repository, Service, Controller, Dto, Config). |
| `src/main/resources/` | Plantillas Thymeleaf (`templates/`), recursos estáticos (`static/js/`, `static/css/`), migraciones SQL (`db/migraciones/`). |
| `src/test/java/com/analista/mzsublimaciones/` | Suites de pruebas automatizadas (Unitarias, Integración, Controller WebMvc). |

---

## 2. Convención para Módulos y Tareas de Trello

Cuando se trabaje sobre una tarjeta de Trello (ej. `[FIN-01]`, `[PED-02]`, `[WEB-04]`):
1. El identificador del módulo corresponde al slug derivado del código y título de la tarjeta:
   - Formato: `<prefijo-modulo>-<nro>-<nombre-abreviado>` (ejemplo: `fin-01-formulario-registro-pagos`).
2. La documentación requerida debe persistirse bajo:
   `docs/requirements/<module-slug>/`
   - `requirement.md`: Historia de usuario, criterios de aceptación (Trello checklist), reglas de negocio y restricciones.
   - `atdd.md`: Especificación formal Gherkin (`# language: es`), matriz de trazabilidad y contratos de interfaz.
   - `implementation-plan.md`: Plan de fases TDD (Red-Green-Refactor), arquitectura, modelos y diagramas Mermaid.
   - `walkthrough.md`: Guía de verificación, comandos de prueba y criterios de aprobación.

---

## 3. Principios de Ingeniería y Calidad (ATDD & TDD)

1. **Test-First Discipline:** No se escribe código de producción sin un test automatizado previo que falle por el motivo esperado.
2. **Estructura AAA Obligatoria:** Todo test unitario debe delimitar visual y conceptualmente sus tres fases:
   - `// ARRANGE`
   - `// ACT`
   - `// ASSERT`
3. **Nomenclatura Semántica:** Formato `should[ExpectedBehavior]_[WhenSpecificCondition]()` o `debe[ComportamientoEsperado]_[CuandoCondicionEspecifica]()`.
4. **STOP GATE:** Al generar planes o especificaciones, el agente debe detenerse para aprobación del usuario antes de modificar o crear código fuente en `src/`.
