# language: es
Característica: Conexión de Bajada de plancha global al cálculo de precio en Edición Remera y Carrito
  Como cliente y administrador de MZ Sublimaciones
  Quiero que el valor global configurado en "Tarifa de estampa -> Bajada de plancha ($)" se sume automáticamente a las remeras personalizadas
  Para que el precio mostrado en Edición Remera coincida exactamente con la cotización del servidor al agregar al carrito

  Esquema del escenario: Edición Remera suma 1 bajada en 1 cara y 1,5 bajadas en Frente + espalda
    Dado que la bajada de plancha global está configurada en <bajadaGlobal>
    Y estoy editando una remera personalizada de técnica "<tecnica>" con precio base <precioBase>
    Y selecciono la estampa "<nombreEstampa>" con precio <precioDiseno>
    Cuando se calcula el desglose de precios en Edición Remera
    Entonces el importe de bajada de plancha debe ser <bajadaAplicada>
    Y el precio total debe ser <totalEsperado>
    Y el desglose visual debe mostrar en orden:
      | etiqueta                    | importe          |
      | Precio de la prenda         | <precioBase>     |
      | + Diseño (<nombreEstampa>)  | <precioDiseno>   |
      | + <etiquetaBajada>          | <bajadaAplicada> |

    Ejemplos:
      | tecnica     | precioBase | nombreEstampa    | precioDiseno | bajadaGlobal | bajadaAplicada | etiquetaBajada            | totalEsperado |
      | SUBLIMACION | 10000      | Logo bolsillo    | 900          | 2500         | 2500           | Bajada de plancha         | 13400         |
      | DTF         | 12000      | Hoja A4          | 3500         | 2500         | 2500           | Bajada de plancha         | 18000         |
      | SUBLIMACION | 10000      | Frente + espalda | 6000         | 2500         | 3750           | Bajada de plancha (1,5×)  | 19750         |
      | DTF         | 12000      | Frente + espalda | 6500         | 3200         | 4800           | Bajada de plancha (1,5×)  | 23300         |

  Esquema del escenario: Consistencia exacta en servidor al cotizar remeras personalizadas (1 cara y doble cara)
    Dado que la bajada de plancha global en base de datos está configurada en <bajadaGlobal>
    Y existe una remera personalizable con precio minorista <precioBase> y tarifa "<nombreEstampa>" de <precioDiseno> en técnica "<tecnica>"
    Cuando el servidor cotiza <cantidad> unidades en PricingEngineService
    Entonces el campo precioBajadaPlancha del ítem debe ser <bajadaAplicada>
    Y el precio unitario aplicado debe ser <unitarioEsperado>
    Y el subtotal de la línea debe ser <subtotalEsperado>

    Ejemplos:
      | tecnica     | precioBase | nombreEstampa    | precioDiseno | bajadaGlobal | cantidad | bajadaAplicada | unitarioEsperado | subtotalEsperado |
      | SUBLIMACION | 10000.00   | Hoja A4 completa | 5000.00      | 2500.00      | 2        | 2500.00        | 17500.00         | 35000.00         |
      | DTF         | 12000.00   | Pecho grande     | 4000.00      | 2500.00      | 3        | 2500.00        | 18500.00         | 55500.00         |
      | SUBLIMACION | 10000.00   | Frente + espalda | 6000.00      | 2500.00      | 2        | 3750.00        | 19750.00         | 39500.00         |
      | DTF         | 12000.00   | Frente + espalda | 6500.00      | 4000.00      | 1        | 6000.00        | 24500.00         | 24500.00         |

  Escenario: Remera personalizada con descuento mayorista aplica mayorista sobre prenda base y mantiene diseño + 1,5 bajadas en doble cara
    Dado que la bajada de plancha global es 2500.00
    Y una remera personalizable tiene precio base 10000.00, precio mayorista 8000.00 desde 10 unidades y estampa "Frente + espalda" de 6000.00
    Cuando se cotizan 10 unidades en el servidor
    Entonces el precio lista unitario debe ser 19750.00
    Y el precio unitario aplicado debe ser 17750.00
    Y el ahorro de línea debe ser 20000.00
    Y el subtotal debe ser 177500.00

  Esquema del escenario: Productos no textiles o sin estampa NO suman bajada de plancha
    Dado que la bajada de plancha global está configurada en 2500.00
    Y se cotiza o edita un producto de tipo "<caso>"
    Cuando se calcula el precio final
    Entonces la bajada de plancha aplicada debe ser 0.00
    Y no debe mostrarse la línea "+ Bajada de plancha" en el editor

    Ejemplos:
      | caso                           |
      | TAZA personalizada Sublimación |
      | Remera básica lisa sin estampa |
      | Pack digital descargable       |

  Escenario: Bajada de plancha configurada en $0 se maneja correctamente sin errores
    Dado que la bajada de plancha global está configurada en 0.00
    Cuando se calcula el precio de una remera personalizada de precio base 10000.00 y estampa 5000.00
    Entonces el precio unitario total debe ser 15000.00 tanto en editor como en servidor

  Escenario: Entrada nula, negativa o inválida de bajada de plancha en frontend se normaliza a 0 sin excepciones
    Dado que el valor recibido de bajada de plancha es nulo, vacío, NaN o negativo
    Cuando se calcula el desglose en Edición Remera
    Entonces no se lanza ninguna excepción
    Y el importe de bajada de plancha se normaliza a 0 sin romper el cálculo de prenda + diseño
