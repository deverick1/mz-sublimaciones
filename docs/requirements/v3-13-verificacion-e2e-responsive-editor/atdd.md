# language: es
# Especificación ATDD — [M13] Accesibilidad Táctil/Teclado, Responsive y Verificación E2E Editor Gelato v3.2

@m13 @gelato @accessibility @responsive @e2e
Característica: Operación accesible por teclado y pantalla táctil más regresión integral v3.2 en /editor
  Como cliente desde celular o teclado asistido
  Quiero mover, centrar y rotar mi estampa sin depender de un puntero fino ni de un viewport de escritorio
  Para completar mi compra personalizada con la misma precisión garantizada al taller

  Antecedentes:
    Dado que la ruta "/editor" sirve la plantilla Thymeleaf "tienda/editor-diseno.html"
    Y el navegador carga "editor-escalas.js", "editor-flujo.js" y "editor-diseno.js"

  # =========================================================================
  # CA-01: Lienzo enfocable, descripción programática y live region
  # =========================================================================
  @CA-01 @mockmvc @accessibility
  Escenario: Exposición semántica del lienzo y ayudas accesibles en /editor
    Cuando un cliente solicita GET "/editor"
    Entonces el estado HTTP debe ser 200
    Y el HTML debe contener el contenedor "#editorCanvasStage" con tabindex "0", role "region" y aria-describedby "editorCanvasHelp"
    Y el HTML debe contener la guía visible "#editorCanvasHelp" y la live region "#editorA11yStatus" con aria-live "polite" y aria-atomic "true"
    Y el selector "#editorTarifaSelect" debe referenciar "#editorTarifaHint" mediante aria-describedby
    Y no debe existir ningún elemento con id "btnAjustar"

  # =========================================================================
  # CA-02: Desplazamiento por teclado, atajos y clamping dentro de zona
  # =========================================================================
  @CA-02 @unit @keyboard
  Esquema del escenario: Cálculo de desplazamiento por flechas en paso fino y grueso
    Cuando el módulo "EditorEscalas" evalúa calcularDesplazamientoTeclado con tecla "<tecla>" y shift "<shift>"
    Entonces debe devolver delta dx=<dx> y dy=<dy> respetando los límites de la zona imprimible

    Ejemplos:
      | tecla      | shift | dx  | dy  |
      | ArrowUp    | false | 0   | -2  |
      | ArrowDown  | false | 0   | 2   |
      | ArrowLeft  | false | -2  | 0   |
      | ArrowRight | false | 2   | 0   |
      | ArrowUp    | true  | 0   | -10 |
      | ArrowDown  | true  | 0   | 10  |
      | ArrowLeft  | true  | -10 | 0   |
      | ArrowRight | true  | 10  | 0   |

  @CA-02 @tablist
  Escenario: Ignorar teclas no direccionales y navegación en pestañas FRENTE/ESPALDA
    Cuando "EditorEscalas.calcularDesplazamientoTeclado" recibe "Enter", "Tab", "Escape" o "a"
    Entonces debe retornar null sin interferir con el foco ni botones del navegador
    Y "#editorTabs" debe permitir alternar entre "FRENTE" y "ESPALDA" mediante ArrowLeft y ArrowRight

  # =========================================================================
  # CA-03: Ergonomía táctil Fabric.js en pointer coarse
  # =========================================================================
  @CA-03 @unit @touch
  Escenario: Ampliación automática de tiradores de rotación en dispositivos táctiles
    Cuando se consulta "EditorEscalas.obtenerConfigControlesCanvas(true)" para puntero táctil
    Entonces debe devolver cornerSize >= 16, touchCornerSize >= 32, padding >= 12 y rotatingPointOffset >= 40
    Y todos los valores táctiles deben ser mayores o iguales a la configuración de escritorio

  # =========================================================================
  # CA-04: CSS responsive mobile-first desde 320px sin recorte ni zoom iOS
  # =========================================================================
  @CA-04 @css @responsive
  Escenario: Reglas CSS de aislamiento de gestos, container queries y área segura móvil
    Al inspeccionar "static/css/editor-diseno.css"
    Entonces "touch-action: none" debe acotarse al lienzo ".canvas-wrapper" y sus elementos canvas internos
    Y debe existir "@media (pointer: coarse)" con objetivos >= 48px y "font-size: max(1rem, 1em)" en ".editor-select"
    Y debe existir "container: editor-sidebar / inline-size" junto a "@container editor-sidebar" para estrechar a 2 columnas
    Y debe existir ".visually-hidden:where(:not(:focus-within, :active))", "#editorCanvasStage:focus-visible" y "env(safe-area-inset-bottom"
    Y no debe aplicarse "overflow-x: hidden" sobre "body.editor-page" en "@media (max-width: 767px)"

  # =========================================================================
  # CA-05: Pipeline End-to-End completo v3.2 y regresión Maven
  # =========================================================================
  @CA-05 @e2e @regression
  Escenario: Flujo completo desde borrador Gelato hasta incremento + y payload Checkout Pro
    Dado un borrador inicial "Remera Sublimada" con 2 unidades en tarifa "8 x 8"
    Cuando el cliente cambia la tarifa a "21 x 29.7", desplaza con "ArrowRight"+"Shift" y "ArrowUp", rota a 270° (-90° normalizado)
    Y guarda con intención de seguir comprando confirmando el ítem en carrito
    Y luego incrementa la cantidad en /carrito de 2 a 5 unidades sin duplicar previews Base64
    Entonces "window.mzCart.extraerArchivosV3Item" debe generar 1 archivo deduplicado con cara "FRENTE", anguloGrados -90, anchoCm 21, altoCm 29.7 y dpiCalculado > 0
    Y la suite completa "./mvnw.cmd test" debe pasar al 100% sin regresiones
