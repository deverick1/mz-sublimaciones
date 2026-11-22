# language: es
# Especificación ATDD — Calculadora Interna de Costos Solo-Diseño (`v3-14`)

@v3-14 @admin @calculadora @solo-diseno
Característica: Calculadora interna de costos y presupuestos solo-diseño para ADMIN
  Como administrador de MZ Sublimaciones
  Quiero simular y actualizar los precios solo-estampa de DTF y Sublimación ante cambios de insumos y cotizar presupuestos rápidos
  Para responder presupuestos con márgenes exactos sin tocar el catálogo público ni recalcular a mano

  # =========================================================================
  # CA-02: Control de acceso exclusivo ADMIN
  # =========================================================================
  @CA-02 @security
  Escenario: Rechazo a roles no autorizados y usuarios sin sesión
    Cuando un usuario anónimo solicita GET "/api/admin/calculadora/configuracion"
    Entonces debe recibir estado HTTP 401
    Y cuando "EMPLEADO" o "CLIENTE" invocan cualquiera de "/api/admin/calculadora/**"
    Entonces deben recibir estado HTTP 403 Forbidden

  # =========================================================================
  # CA-02 / CA-03: Seed V8, Simulación sin persistir y Aplicación
  # =========================================================================
  @CA-01 @CA-03 @bigdecimal
  Escenario: Carga inicial de 10 dimensiones, simulación previa de aumento de metro DTF y guardado
    Dado que un "ADMIN" consulta GET "/api/admin/calculadora/configuracion"
    Entonces recibe 200 OK con "costoMetroDtf" igual a 23000.00, "costoHojaA4Sublimacion" igual a 420.00 y 10 dimensiones (5 DTF y 5 SUBLIMACION)
    Cuando el "ADMIN" envía POST "/api/admin/calculadora/simular" con "costoMetroDtf" = 30000.00, "margenDtfPct" = 50.00, "mermaDtfPct" = 0.00 y "redondeoDtf" = 100
    Entonces para "1m completo" el costo nuevo es 30000.00, el precio nuevo es 45000.00 y la ganancia neta es 15000.00
    Y para "Pecho / A4 (6/m)" el costo nuevo es 5000.00 y el precio nuevo es 7500.00
    Pero GET "/api/admin/calculadora/configuracion" sigue mostrando 23000.00 sin haber guardado cambios
    Y GET "/api/publico/tarifas" mantiene intactos los precios de prendas con remera
    Cuando el "ADMIN" envía POST "/api/admin/calculadora/aplicar" con esa configuración
    Entonces POST "/api/admin/calculadora/aplicar" retorna 200 OK y GET "/api/admin/calculadora/configuracion" refleja 30000.00 persistido

  # =========================================================================
  # CA-04: Presupuestador multi-dimensión DTF y Sublimación
  # =========================================================================
  @CA-04 @presupuestador
  Escenario: Cotización rápida de mezcla de estampas DTF y Sublimación por tramos
    Cuando un "ADMIN" envía POST "/api/admin/calculadora/presupuestar" en "DTF" con 6 unidades "Logo chico (12/m)" y 3 unidades "Pecho / A4 (6/m)"
    Entonces "metrosDtfTotales" debe ser 1.00, "cantidadTotalEstampas" debe ser 9 y "gananciaNeta" igual a "precioTotal - costoTotal"
    Cuando el "ADMIN" envía POST "/api/admin/calculadora/presupuestar" en "SUBLIMACION" con 6 unidades "Hoja A4 completa"
    Entonces "tramoAplicado" debe ser "TRAMO_2_SEMI_MAYORISTA", "hojasA4Totales" debe ser 6.00 y "bajadasPlanchaTotales" debe ser 6

  # =========================================================================
  # CA-05: Vista /admin y validación JS
  # =========================================================================
  @CA-05 @ui @node
  Escenario: Renderizado de vista Calculadora en /admin y validación cliente
    Cuando se solicita GET "/admin"
    Entonces responde 200 OK conteniendo "#view-calculadora", "#calcConfigForm", "#calcCostoMetroDtf", "#btnSimularCalc", "#btnAplicarCalc", "#calcMatrizBody", "#btnCopiarPresupuesto" y "js/calculadora-admin.js"
    Y "validarConfigCalculadora" en "js/calculadora-admin.js" rechaza costos <= 0 o márgenes de sublimación invertidos
