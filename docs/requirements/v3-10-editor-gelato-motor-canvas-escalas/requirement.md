# Requerimiento de Negocio — [M10] Motor Canvas Gelato, Escalas Bloqueadas por Tarifa y Rotación

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M10` |
| **Module Slug** | `v3-10-editor-gelato-motor-canvas-escalas` |
| **Guía Maestra** | [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Dependencias** | `M01`–`M09` (`✅ Completado`) |
| **Esquema DB** | Sin cambios de esquema (consume `tarifas_estampado` vía `GET /api/publico/tarifas`). |

---

## 2. Historias de Usuario

1. **HU-01 — Como Cliente de la tienda online,**  
   **necesito** elegir en la barra lateral del editor el **"Tamaño de estampa"** (`TarifaEstampado`: Logo bolsillo `8 x 8`, Logo chico `10 x 10`, Media hoja `21 x 14.8`, Hoja A4 `21 x 29.7`, Frente + espalda `2 hojas A4`, o medidas DTF),  
   **para** ver sobre el mockup de la prenda el tamaño real proporcional de mi diseño y el precio unitario actualizado al instante sin poder agrandar ni achicar manualmente la estampa fuera de lo tarifado.

2. **HU-02 — Como Cliente de la tienda online,**  
   **necesito** subir mi imagen (`PNG`/`JPG`), moverla libremente dentro del área imprimible delimitada y rotarla con controles precisos (`-90°`, `+90°`, `0°`, slider `-180°..+180°` o tirador superior de Fabric.js),  
   **para** ubicar mi estampa exactamente donde deseo en el frente o espalda de la prenda con retroalimentación real de calidad DPI.

3. **HU-03 — Como Equipo de Ingeniería / QA (`atdd-tdd-aaa-specialist`),**  
   **necesito** desacoplar el cálculo matemático puro en un módulo JS verificable (`editor-escalas.js`) y validar la vista `/editor` junto con el bloqueo de tiradores y normalización de ángulos bajo tests automatizados AAA,  
   **para** asegurar fidelidad milimétrica respecto a las 10 tarifas oficiales de `V2__m02_insumos_tarifas_catalogo.sql` sin regresiones en las vistas existentes.

---

## 3. Criterios de Aceptación

### `CA-01` — Selector `"Tamaño de estampa"` y Precio en Barra Lateral (`/editor`)
1. La plantilla [`editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html) incorpora el bloque `#editorTarifaGroup` con `<select id="editorTarifaSelect" aria-label="Tamaño de estampa">` y el indicador de dimensiones físicas `#editorDimensionesFisicasBadge`.
2. [`editor-diseno.js`](../../../src/main/resources/static/js/editor-diseno.js) consulta `GET /api/publico/tarifas` (filtrando por la técnica del ítem cuando corresponda: `SUBLIMACION` o `DTF`) y puebla `#editorTarifaSelect` con opciones `<nombreEstampa> (<medidaCm>) — <precioTramo1>`.
3. Al cambiar la opción en `#editorTarifaSelect`, se actualizan `#editorProductPrice`, `#editorDimensionesFisicasBadge`, `#editorTarifaHint` y la visibilidad de las pestañas `FRENTE`/`ESPALDA` si `isDobleCaraTarifa(tarifa)` es verdadero.
4. Para tazas (`TAZA`), `#editorTarifaGroup` permanece oculto y `#editorDimensionesFisicasBadge` muestra las dimensiones fijas configuradas del área imprimible (`20 × 9.5 cm`).

### `CA-02` — Motor Matemático de Escala Proporcional desde `medidaCm`
1. El módulo [`editor-escalas.js`](../../../src/main/resources/static/js/modulos/editor-escalas.js) implementa `parsearMedidaCm(medidaCmStr, areaAnchoCm, areaAltoCm)` soportando todas las filas oficiales de Sublimación y DTF (`'8 x 8'`, `'10 x 10'`, `'21 x 14.8'`, `'21 x 29.7'`, `'2 hojas A4'`, `'21 x 30'`, `'28 x 35'`, `'40 x 50'`, `'1m completo'`), acotando el resultado a `[areaAnchoCm, areaAltoCm]` (`30 × 40 cm` remera, `20 × 9.5 cm` taza) y usando `10 × 10` ante entradas inválidas.
2. `calcularEscalaBloqueadaPorTarifa(imgW, imgH, tarifa, configZona, mockupScale)` calcula una escala uniforme (`scaleLocked = Math.min(boxWpx / imgW, boxHpx / imgH)`) que respeta exactamente la relación de aspecto original de la imagen subida.

### `CA-03` — Bloqueo Estricto de Redimensionamiento Manual
1. El botón legado `#btnAjustar` (*"Ajustar al área"*) queda completamente eliminado tanto de [`editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html) como de [`editor-diseno.js`](../../../src/main/resources/static/js/editor-diseno.js).
2. `crearOpcionesBloqueoEscala(scaleLocked)` fija `scaleX === scaleY === scaleLocked` junto con `lockScalingX: true`, `lockScalingY: true`, `lockUniScaling: true`, `lockSkewingX: true`, `lockSkewingY: true` y `lockScalingFlip: true`.
3. `CONTROLES_SOLO_ROTACION` oculta los 8 tiradores de escala (`tl`, `tr`, `bl`, `br`, `ml`, `mr`, `mt`, `mb` en `false`) dejando visible únicamente `mtr: true`.
4. Un listener defensivo en `object:scaling` restaura la escala bloqueada por tarifa si algún evento intentara alterarla.

### `CA-04` — Movimiento Acotado al Área Imprimible (*Clamping*)
1. El cliente puede arrastrar libremente su imagen en el lienzo dentro del rectángulo imprimible (`zonaVisual`), sin posibilidad de perderla fuera de la zona delimitada.
2. `limitarPosicionEnZona(left, top, scaledW, scaledH, angleDeg, zonaPx)` calcula el *bounding box* rotado y acota `{ left, top }` dentro de `zonaPx` (centrando automáticamente si la estampa cubre todo el ancho o alto disponible).

### `CA-05` — Controles Dedicados de Rotación y Sincronización Bidireccional
1. [`editor-diseno.html`](../../../src/main/resources/templates/tienda/editor-diseno.html) expone los botones `#btnRotarIzq` (`-90°`), `#btnRotarDer` (`+90°`), `#btnResetRotacion` (`0°`) y el control nativo `<input type="range" id="inputAnguloRotacion" min="-180" max="180" step="1" value="0">` con `<output id="editorAnguloValor">`.
2. Rotar mediante el tirador superior (`mtr`) de Fabric.js actualiza en tiempo real `#inputAnguloRotacion`, `--control-value`, `aria-valuetext` y `#editorAnguloValor` mediante `normalizarAngulo(angulo)`.
3. Mover el slider o pulsar los botones aplica el nuevo ángulo normalizado sobre `currentImage`, re-acota la posición si hace falta y marca cambios sin guardar.

### `CA-06` — Cálculo Determinístico de DPI y Compatibilidad de Subida `M03`
1. `calcularDpiFisico(originalW, scaledW, zonaWpx, areaAnchoCm)` y `clasificarCalidadDpi(dpi)` recalculan y muestran la calidad real (`baja` `< 120`, `buena` `120–249`, `excelente` `>= 250`) en `#qualityBadge` cada vez que cambia la imagen o el `"Tamaño de estampa"`.
2. El guardado en `#btnGuardarDiseno` acepta las claves modernas de `M03` (`uploadData.storageKey || uploadData.clave`, `uploadData.nombreOriginal || uploadData.nombre`) manteniendo retrocompatibilidad.

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Cero Cambios de Base de Datos en M10):** No se crean migraciones Flyway ni se altera `pom.xml`.
* **RN-02 (Proporción Sagrada):** La escala aplicada a una imagen subida jamás deforma (`scaleX === scaleY`).
* **RN-03 (Modern Web Guidance):** El slider de rotación utiliza `<input type="range">` nativo con reglas WebKit y Firefox separadas y fallback `@supports not (opacity: progress(1, 0, 100))` para barras de progreso cross-browser.
* **RN-04 (Stop Gate M10 -> M11):** No se modifican `detalle-producto.js`, `carrito.js` ni `carrito-estado.js` en `M10`; su flujo dual pertenece al módulo `M11`.
