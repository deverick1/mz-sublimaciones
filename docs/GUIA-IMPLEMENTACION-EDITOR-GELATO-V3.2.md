# Gelato-Style Online Product Customization Editor (v3.2) — Architecture & Modular Implementation Guide

> [!IMPORTANT]
> **TARGET EXECUTOR:** `Gemini 4 Neon` (running in **Orchestrator** mode)
> **PROJECT:** MZ Sublimaciones (`Spring Boot 3.5.14`, `Java 17/21`, `MySQL 8.4`, `Thymeleaf`, `Vanilla JS ES6+`, `Fabric.js 5.3.1`)
> **BASE BASELINE:** MVP v3.1 (`M01`–`M09` completed, `438/438` passing tests on branch `refactor/mvp-v3`)

---

## 0. Mandatory Execution Rules for Gemini 4 Neon (Orchestrator)

> [!CAUTION]
> **STRICT ORCHESTRATOR GOVERNANCE — READ BEFORE EXECUTING ANY STEP:**
> 1. **MANDATORY SKILL `/atdd-tdd-aaa-specialist`:**
>    Before writing any test or production code in any module, you **MUST** load and enforce the `/atdd-tdd-aaa-specialist` skill (`C:\Users\Alexis\.gemini\skills\atdd-tdd-aaa-specialist\SKILL.md`) and comply with `AGENTS.md`:
>    - **Phase 0 (Documentation-First):** Generate `requirement.md`, `atdd.md` (`# language: es`), and `implementation-plan.md` inside `docs/requirements/<module-slug>/`.
>    - **Phase 1 (TDD RED):** Write automated failing tests first (`JUnit 5` / `MockMvc` / JS verification tests). Every test method **MUST** follow semantic naming (`debe[ComportamientoEsperado]_[CuandoCondicionEspecifica]()`) and include explicit `// ARRANGE`, `// ACT`, and `// ASSERT` markers.
>    - **Phase 2 (TDD GREEN):** Write the minimum production code needed to make the failing tests pass.
>    - **Phase 3 (TDD REFACTOR & Walkthrough):** Refactor cleanly, run `./mvnw.cmd test` (zero failures, zero errors), and write `docs/requirements/<module-slug>/walkthrough.md`.
> 2. **MANDATORY SKILL `/modern-web-guidance`:**
>    Whenever editing HTML, CSS, or client-side JavaScript (`editor-diseno.html`, `editor-diseno.css`, `editor-diseno.js`, `detalle-producto.js`, `carrito.js`), follow the `/modern-web-guidance` skill (`C:\Users\Alexis\.gemini\config\plugins\modern-web-guidance-plugin\skills\modern-web-guidance\SKILL.md`).
> 3. **STRICT MODULE-TO-MODULE STOP GATE (DO NOT ADVANCE WITHOUT USER APPROVAL):**
>    - Within a single module, execute all internal phases (`Phase 0` $\rightarrow$ `Phase 1 RED` $\rightarrow$ `Phase 2 GREEN` $\rightarrow$ `Phase 3 REFACTOR`) continuously without pausing between internal phases.
>    - **HARD STOP BETWEEN MODULES:** As soon as a module (`M10`, `M11`, `M12`, or `M13`) reaches `100% GREEN` and its `walkthrough.md` is saved, you **MUST STOP IMMEDIATELY** and ask the user for explicit confirmation before starting the next module. **NEVER execute two modules in a single unapproved run.**

---

## 1. Archaeological Codebase Audit: Reuse vs. Rewrite Strategy

An audit of the Git commit history (`feature/editor-diseno-online`, commits `df36439`, `0e08197`, `138b1a4`, `9ed55e7`, `01252b3`, `ad99e2f`) confirmed that **an earlier version of the online Fabric.js editor is already present in the repository**:

| Existing Asset Path | Status in Repo | What It Already Provides (Reuse 80%) | Delta Required for Gelato v3.2 (Evolve 20%) |
| :--- | :--- | :--- | :--- |
| `src/main/resources/templates/tienda/editor-diseno.html` | Exists (114 lines) | Full-screen 2-column layout (`.editor-canvas-container` + `.editor-sidebar`), `<canvas id="editorCanvas">`, `FRENTE`/`ESPALDA` tabs (`#editorTabs`), file upload input (`#editorFileInput`), DPI badge (`#qualityBadge`), Fabric.js `5.3.1` CDN script. | 1. Add `"Tamaño de estampa"` selector (`#editorTarifaSelect`) in sidebar.<br>2. Remove `"Ajustar al área"` button (`#btnAjustar`).<br>3. Add rotation controls (`-90°`, `+90°`, `0°`, slider `-180°..+180°`).<br>4. Replace footer actions with dual CTAs: **`"Guardar y Volver al Catálogo"`** (`#btnGuardarYSeguir`) and **`"Guardar e Ir al Carrito"`** (`#btnGuardarEIrAlCarrito`). |
| `src/main/resources/static/js/editor-diseno.js` | Exists (491 lines) | `CONFIG` object with `1024x1024` coordinate mapping (`500 / 1024` scale), dashed printable zone (`zona.x, y, w, h`), `clipPath` masking, `checkQuality()` DPI badge, `canvas.toDataURL()` JPEG snapshot, `FRENTE`/`ESPALDA` state serialization. | 1. Fetch/receive active `TarifaEstampado` options and parse `medidaCm` (`"8x8 cm"`, `"10x10 cm"`, `"21x14.8 cm"`, `"21x29.7 cm"`).<br>2. Lock manual resize handles (`lockScalingX: true`, `lockScalingY: true`, `setControlsVisibility({ tl:false, tr:false, bl:false, br:false, ml:false, mr:false, mt:false, mb:false, mtr:true })`).<br>3. Auto-scale image strictly from selected `TarifaEstampado.medidaCm`.<br>4. Clamp movement so image stays inside printable zone.<br>5. Fix `/api/publico/disenos/upload` response keys (`storageKey`, `nombreOriginal` instead of legacy `clave`, `nombre`). |
| `src/main/resources/static/css/editor-diseno.css` | Exists (443 lines) | Responsive layout grid, sidebar card styling, quality badge colors (`.baja`, `.buena`, `.excelente`), button styles. | Add styles for `.editor-tarifa-selector`, `.editor-rotation-controls`, and dual footer CTA buttons. |
| `src/main/resources/static/img/mockups/` | Exists (4 images) | `remera.jpg` ($1024\times1024$), `remera_espalda.jpg` ($1024\times1024$), `taza.jpg`, `mug_isolated_on_background.jpg` ($1024\times1024$). | Keep existing mockups and support color/category lookup table with fallback to default mockups. |

> [!TIP]
> **ARCHITECTURAL DECISION — EVOLVE IN-PLACE (DO NOT REBUILD FROM SCRATCH):**
> Reusing and refactoring `editor-diseno.html`, `editor-diseno.js`, and `editor-diseno.css` preserves the existing visual theme, `500 / 1024` Fabric.js coordinate system, `clipPath` setup, and DPI indicator while eliminating legacy bugs (such as `uploadData.clave` vs `uploadData.storageKey` and premature cart insertion).

---

## 2. Functional Requirements & Mathematical Scaling Model

### 2.1 Core Business Rules
1. **Garment Mockup Background:** The canvas background displays the template/photo of the chosen garment (`Remera Frente`, `Remera Espalda`, `Taza`, etc.) with a dashed printable area box (`Área Imprimible`).
2. **Image Upload, Free Movement & Free Rotation:** The customer uploads a `PNG` or `JPG` image (`<= 25 MB`), drags it anywhere inside the printable area, and rotates it freely (`mtr` handle or sidebar rotation buttons/slider).
3. **Strict Print-Size Scaling Lock (No Manual Resize):**
   - The customer **CANNOT manually enlarge or shrink the image** on the canvas.
   - Instead, the image dimensions on the garment are **100% governed by the `"Tamaño de estampa"` (`TarifaEstampado`) selector in the editor sidebar** (e.g., *Logo bolsillo 8x8 cm*, *Logo chico 10x10 cm*, *Media hoja A5 21x14.8 cm*, *Hoja A4 21x29.7 cm*, *Frente + espalda 2 hojas A4*, or *DTF 10x10 / 21x30 / 28x35 / 40x50 / 1m*).
   - Changing the `"Tamaño de estampa"` in the sidebar immediately resizes the image on the canvas to the exact physical proportion of that print size relative to the garment's printable zone and updates the item's unit price in real time.
4. **Dual Post-Editor Navigation (Continue Shopping vs. Go to Cart):**
   - When the customer finishes designing the garment in the editor, they have **two explicit save actions**:
     1. **`"Guardar y Seguir Comprando"` (Save to Cart & Return to Catalog `/catalogo`):** Saves the customized garment (with its uploaded file `storageKey`, preview snapshot, selected `TarifaEstampado`, and coordinates) into the shopping cart (`mz_cart`) and redirects back to `/catalogo` so the customer can buy a plain basic garment (`FISICO_BASICO`) or customize another garment (`FISICO_PERSONALIZADO`).
     2. **`"Guardar e Ir al Carrito"` (Save to Cart & Go to `/carrito`):** Saves the customized garment into `mz_cart` and redirects to `/carrito`.
5. **Cart Quantity Adjustment (`+` / `-`):**
   - Inside `/carrito`, the customer can increment (`+`) or decrement (`-`) the quantity of that customized garment with that exact same design, automatically recalculating sublimation volume tiers ($Q_{\text{sub}}$).

---

### 2.2 Mathematical Model for Physical Print-Size Scaling (`medidaCm -> Canvas px`)

Each garment mockup defines a calibrated physical printable zone:

| Template Key | Mockup Image Path | Printable Zone in $1024\times1024$ (`x, y, w, h`) | Printable Zone in $500\times500$ Canvas (`zonaW_px x zonaH_px`) | Physical Printable Area ($W_{\text{area\_cm}} \times H_{\text{area\_cm}}$) |
| :--- | :--- | :--- | :--- | :--- |
| `remera_frente` | `/img/mockups/remera.jpg` | `x: 300, y: 240, w: 424, h: 520` | $207.03\text{ px} \times 253.91\text{ px}$ | $30.0\text{ cm} \times 40.0\text{ cm}$ |
| `remera_espalda` | `/img/mockups/remera_espalda.jpg` | `x: 300, y: 220, w: 424, h: 540` | $207.03\text{ px} \times 263.67\text{ px}$ | $30.0\text{ cm} \times 40.0\text{ cm}$ |
| `taza` | `/img/mockups/mug_isolated_on_background.jpg` | `x: 310, y: 310, w: 330, h: 380` | $161.13\text{ px} \times 185.55\text{ px}$ | $20.0\text{ cm} \times 9.5\text{ cm}$ |

#### Step 1: Parse `TarifaEstampado.medidaCm`
Given `tarifa.medidaCm` (e.g., `"8x8 cm"`, `"10x10 cm"`, `"21x14.8 cm"`, `"21x29.7 cm"`, `"2x 21x29.7 cm"`):
- Extract regex `/(\d+(?:[.,]\d+)?)\s*x\s*(\d+(?:[.,]\d+)?)/i` (ignoring any leading `"2x "` multiplier prefix):
  $$W_{\text{tarifa\_cm}} = \text{parseFloat}(m_1), \quad H_{\text{tarifa\_cm}} = \text{parseFloat}(m_2)$$
- Clamp dimensions to the garment's maximum printable physical zone:
  $$W_{\text{target\_cm}} = \min(W_{\text{tarifa\_cm}}, W_{\text{area\_cm}}), \quad H_{\text{target\_cm}} = \min(H_{\text{tarifa\_cm}}, H_{\text{area\_cm}})$$

#### Step 2: Convert Physical Centimeters to Canvas Pixels
$$W_{\text{box\_px}} = \text{zonaW\_px} \times \left(\frac{W_{\text{target\_cm}}}{W_{\text{area\_cm}}}\right), \quad H_{\text{box\_px}} = \text{zonaH\_px} \times \left(\frac{H_{\text{target\_cm}}}{H_{\text{area\_cm}}}\right)$$

#### Step 3: Compute Locked Uniform Aspect-Ratio Scale (`scaleX = scaleY`)
For an uploaded image with natural dimensions $(\text{imgW}_{\text{orig}}, \text{imgH}_{\text{orig}})$:
$$\text{scaleLocked} = \min\left(\frac{W_{\text{box\_px}}}{\text{imgW}_{\text{orig}}}, \; \frac{H_{\text{box\_px}}}{\text{imgH}_{\text{orig}}}\right)$$

#### Step 4: Enforce Fabric.js Scaling Lock
```javascript
fabricImg.set({
    scaleX: scaleLocked,
    scaleY: scaleLocked,
    lockScalingX: true,
    lockScalingY: true,
    lockUniScaling: true,
    lockSkewingX: true,
    lockSkewingY: true,
    lockScalingFlip: true,
    originX: 'center',
    originY: 'center'
});

fabricImg.setControlsVisibility({
    tl: false, tr: false, bl: false, br: false,
    ml: false, mr: false, mt: false, mb: false,
    mtr: true // Only top rotation handle enabled
});
```

#### Step 5: Deterministic Physical DPI Calculation
$$\text{anchoImpresoCm} = W_{\text{area\_cm}} \times \left(\frac{\text{fabricImg.getScaledWidth()}}{\text{zonaW\_px}}\right)$$
$$\text{DPI} = \text{round}\left(\frac{\text{imgW}_{\text{orig}}}{\text{anchoImpresoCm} / 2.54}\right)$$

---

## 3. End-to-End Customer Journey Diagrams (Updated with Dual Exit Paths)

### 3.1 Customer Flow Diagram (`Catalog -> Modal -> Gelato Editor -> Catalog OR Cart`)

```mermaid
flowchart LR
    A["Catalog (/catalogo)"] --> B["Product Modal"]
    B -->|"FISICO_BASICO / DISENO_PROPIO"| G["Shopping Cart (/carrito)"]
    B -->|"FISICO_PERSONALIZADO: Select Color, Size, Technique & Initial Qty -> Click 'Diseñar Prenda'"| C["Gelato Editor (/editor)"]
    C --> D["1. Upload PNG/JPG\n2. Select 'Tamaño de estampa' (Locked Scale)\n3. Move & Rotate on Garment"]
    D -->|"Option A: 'Guardar y Seguir Comprando'"| E["Upload to /api/publico/disenos/upload\n& Save Item to mz_cart"]
    D -->|"Option B: 'Guardar e Ir al Carrito'"| F["Upload to /api/publico/disenos/upload\n& Save Item to mz_cart"]
    E -->|"Redirect to /catalogo"| A
    F -->|"Redirect to /carrito"| G
    G --> H["Increment (+) / Decrement (-) Quantity\nwith Same Design & Recalculate Q_sub"]
```

### 3.2 Technical Sequence Diagram

```mermaid
sequenceDiagram
    actor Customer
    participant Modal as Product Detail Modal (detalle-producto.js)
    participant Draft as Session Draft / Cart State (carrito-estado.js)
    participant Editor as Gelato Editor (/editor - editor-diseno.js)
    participant API as Backend API (Tarifas & DisenoUploadController)
    participant Cart as Shopping Cart (/carrito - carrito.js)

    Customer->>Modal: Selects Color, Size, Technique (SUBLIMACION/DTF) & Qty
    Customer->>Modal: Clicks "Diseñar prenda en el Editor"
    Modal->>Draft: Saves draft configuration (mz_editor_draft)
    Modal->>Editor: Redirects to /editor?draft=true (or /editor?item=id for re-edit)
    Editor->>API: GET /api/publico/tarifas-estampado?tecnica=SUBLIMACION
    API-->>Editor: Active TarifaEstampado list (id, nombre, medidaCm, precioExtra, requiereAmbosLados)
    Editor->>Editor: Renders garment mockup + printable zone + Sidebar 'Tamaño de estampa'
    Customer->>Editor: Uploads PNG/JPG image
    Editor->>Editor: Computes scaleLocked from selected TarifaEstampado.medidaCm & locks resize handles
    Customer->>Editor: Changes 'Tamaño de estampa' (e.g. Logo 8x8 -> Hoja A4 21x29.7)
    Editor->>Editor: Auto-updates image scale, clamps position, recalculates DPI & Unit Price
    Customer->>Editor: Drags (X,Y) and Rotates (angle) image inside printable zone
    alt Customer clicks "Guardar y Seguir Comprando" (#btnGuardarYSeguir)
        Editor->>API: POST /api/publico/disenos/upload (Multipart file)
        API-->>Editor: 201 Created { storageKey, nombreOriginal, contentType, tamanoBytes }
        Editor->>Draft: Commits customized item + geometry + preview into mz_cart
        Editor->>Customer: Redirects to /catalogo (can add basic items or design another garment)
    else Customer clicks "Guardar e Ir al Carrito" (#btnGuardarEIrAlCarrito)
        Editor->>API: POST /api/publico/disenos/upload (Multipart file)
        API-->>Editor: 201 Created { storageKey, nombreOriginal, contentType, tamanoBytes }
        Editor->>Draft: Commits customized item + geometry + preview into mz_cart
        Editor->>Cart: Redirects to /carrito
    end
    Customer->>Cart: Clicks [+] or [-] on customized garment
    Cart->>Draft: Updates quantity & calls POST /api/publico/carrito/calcular-precio (Q_sub)
```

---

## 4. Mockup Images Directory, Technical Specs & AI Generation Guide

### 4.1 Project Directory Path for Mockups
All garment mockup templates live in:
```text
src/main/resources/static/img/mockups/
```

Currently available files in `src/main/resources/static/img/mockups/`:
- `remera.jpg` ($1024 \times 1024\text{ px}$ — Front T-shirt mockup)
- `remera_espalda.jpg` ($1024 \times 1024\text{ px}$ — Back T-shirt mockup)
- `mug_isolated_on_background.jpg` ($1024 \times 1024\text{ px}$ — White ceramic mug mockup)
- `taza.jpg` ($1024 \times 1024\text{ px}$ — Alternate mug mockup)

### 4.2 Recommended Naming Convention & Technical Specs for New Mockups
When adding new garment or color mockups to `src/main/resources/static/img/mockups/`, use the following naming convention and format:
- **Resolution & Aspect Ratio:** **Strictly $1024 \times 1024\text{ px}$ (1:1 Square)**, `.jpg` or `.webp` (`< 300 KB` per file). The Fabric.js canvas (`500x500`) scales coordinates by `500 / 1024`, so every $1024 \times 1024$ image aligns without any code changes.
- **Recommended Filenames to Add in `src/main/resources/static/img/mockups/`:**
  - `remera-blanca-frente.jpg` / `remera-blanca-espalda.jpg` (White crew-neck t-shirt, essential for Sublimation)
  - `remera-negra-frente.jpg` / `remera-negra-espalda.jpg` (Black crew-neck t-shirt, essential for DTF)
  - `remera-gris-frente.jpg` / `remera-gris-espalda.jpg` (Heather gray crew-neck t-shirt)
  - `buzo-negro-frente.jpg` / `buzo-negro-espalda.jpg` (Hoodie / sweatshirt front & back)
  - `taza-blanca.jpg` (11oz white sublimation mug, front-facing flat cylinder view)
  - `gorra-frente.jpg` (Trucker cap front panel view)

### 4.3 Where to Generate or Download High-Quality Mockups (Plus Ready-to-Use AI Prompts)

#### Option A: Free / Freemium POD Mockup Repositories (Ready for Print-on-Demand)
1. **Gelato / Printful / Printify Free Mockup Generators:** Export flat-lay $1024 \times 1024$ blank product templates.
2. **Freepik / Rawpixel / Mockey.ai (`https://mockey.ai`):** Free 1:1 studio garment mockups without watermarks.
3. **Unsplash / Pexels:** Search `"blank white t-shirt flat lay square"`.

#### Option B: Generate Custom Studio Mockups with AI (Midjourney v6 / ChatGPT DALL-E 3 / Google ImageFX / Ideogram)
Copy and paste these exact prompts (set aspect ratio to **`1:1` Square, $1024 \times 1024$**):

- **Prompt 1 — Blank White Sublimation T-Shirt (Front):**
  > `Product photography of a completely blank plain white crew-neck cotton-polyester t-shirt, front view, symmetrical ghost mannequin or clean flat lay, centered in frame, soft studio lighting, subtle realistic fabric folds, solid light neutral gray background (#F4F4F6), e-commerce print-on-demand mockup template, no logos, no tags, 8k, 1:1 square aspect ratio`
- **Prompt 2 — Blank White Sublimation T-Shirt (Back):**
  > `Product photography of a completely blank plain white crew-neck cotton-polyester t-shirt, back view, symmetrical ghost mannequin or clean flat lay, centered in frame, soft studio lighting, subtle realistic fabric folds, solid light neutral gray background (#F4F4F6), e-commerce print-on-demand mockup template, no logos, 8k, 1:1 square aspect ratio`
- **Prompt 3 — Blank Black DTF T-Shirt (Front):**
  > `Product photography of a completely blank plain matte black crew-neck cotton t-shirt, front view, symmetrical ghost mannequin or clean flat lay, centered in frame, soft studio lighting, visible fabric texture, solid light neutral gray background (#F4F4F6), e-commerce print-on-demand mockup template, no logos, 8k, 1:1 square aspect ratio`
- **Prompt 4 — Blank 11oz White Sublimation Mug:**
  > `Product photography of a completely blank plain white 11oz ceramic coffee mug, straight front-facing orthographic view, handle on the right side, centered in frame, soft studio lighting, solid light neutral gray background (#F4F4F6), print-on-demand mockup template, no logos, 1:1 square aspect ratio`

---

## 5. Modular Implementation Roadmap (`M10` – `M13`)

> [!WARNING]
> **EXECUTION REMINDER FOR GEMINI 4 NEON (ORCHESTRATOR):**
> - Apply `/atdd-tdd-aaa-specialist` on every module (`Phase 0 Docs/ATDD` $\rightarrow$ `Phase 1 TDD RED` $\rightarrow$ `Phase 2 TDD GREEN` $\rightarrow$ `Phase 3 TDD REFACTOR & Walkthrough`).
> - **STOP AND WAIT FOR USER APPROVAL** at the end of `M10`, at the end of `M11`, at the end of `M12`, and at the end of `M13`.

---

### Module `M10`: Gelato Canvas Engine, Locked Print-Size Scaling & Rotation
- **Module Slug:** `docs/requirements/v3-10-editor-gelato-motor-canvas-escalas/`
- **Goal:** Evolve `editor-diseno.html`, `editor-diseno.css`, and `editor-diseno.js` so that the sidebar displays the `"Tamaño de estampa"` (`TarifaEstampado`) selector, locks manual resizing (`scaleX/scaleY`) on the Fabric.js canvas, auto-scales the uploaded image proportionally to `medidaCm`, enforces boundary clamping inside the printable zone, and provides dedicated rotation controls.
- **Files to Modify / Create:**
  - `docs/requirements/v3-10-editor-gelato-motor-canvas-escalas/{requirement.md, atdd.md, implementation-plan.md, walkthrough.md}`
  - `src/main/resources/templates/tienda/editor-diseno.html`
    - Add sidebar section `"1. Tamaño de estampa"` with `<select id="editorTarifaSelect" aria-label="Tamaño de estampa">` and physical dimensions badge (`#editorDimensionesFisicasBadge`).
    - Remove `#btnAjustar` (`"Ajustar al área"`).
    - Add `"3. Posición y Rotación"` controls: `#btnCentrar`, `#btnRotarIzq` (`-90°`), `#btnRotarDer` (`+90°`), `#btnResetRotacion` (`0°`), and `<input type="range" id="inputAnguloRotacion" min="-180" max="180" step="1" value="0">`.
  - `src/main/resources/static/css/editor-diseno.css`
    - Style the print-size selector, physical dimension pill, and rotation toolbar.
  - `src/main/resources/static/js/editor-diseno.js`
    - Implement pure helper `parsearMedidaCm(medidaCmStr, areaFisicaCm)` and `calcularEscalaBloqueadaPorTarifa(imgW, imgH, tarifa, configZona, mockupScale)`.
    - Fetch active `TarifaEstampado` for the item's `tecnicaAplicada` from `/api/publico/tarifas-estampado?tecnica=...` and populate `#editorTarifaSelect`.
    - Lock all resize handles (`lockScalingX: true`, `lockScalingY: true`, `lockSkewingX: true`, `lockSkewingY: true`, `setControlsVisibility({ tl:false, tr:false, bl:false, br:false, ml:false, mr:false, mt:false, mb:false, mtr:true })`).
    - Listen to `#editorTarifaSelect` `change`: recalculate `scaleLocked`, update `tarifaEstampadoId`, `tarifaNombre`, `medidaCm`, `precioExtraTarifa`, toggle `FRENTE + ESPALDA` tabs when `requiereAmbosLados === true`, clamp image inside printable bounds, and update `#editorProductPrice` + `#qualityBadge`.
    - Clamp `object:moving` and `object:rotating` so the image center/bounding box cannot leave the dashed printable area.
  - `src/test/java/com/analista/mzsublimaciones/View/ViewRenderingTest.java` (and dedicated unit/view test `EditorDisenoGelatoViewTest.java`)
    - Verify using AAA tests (`// ARRANGE`, `// ACT`, `// ASSERT`) that `/editor` renders `#editorTarifaSelect`, `#inputAnguloRotacion`, `#btnRotarIzq`, `#btnRotarDer`, does not contain `#btnAjustar`, and passes `node --check`.
- **STOP GATE M10:** Run `./mvnw.cmd test`, generate `walkthrough.md`, and **STOP to request user confirmation before starting `M11`**.

---

### Module `M11`: Catalog $\rightarrow$ Gelato Editor $\rightarrow$ Dual Exit (Continue Shopping vs. Go to Cart) & Quantity Stepping
- **Module Slug:** `docs/requirements/v3-11-flujo-catalogo-editor-carrito/`
- **Goal:** Connect the Product Detail Modal (`detalle-producto.js`), the Gelato Editor (`editor-diseno.js`), and the Shopping Cart (`carrito-estado.js`, `carrito.js`) with a clean draft workflow and dual save buttons (`"Guardar y Seguir Comprando"` $\rightarrow$ `/catalogo` vs. `"Guardar e Ir al Carrito"` $\rightarrow$ `/carrito`).
- **Files to Modify / Create:**
  - `docs/requirements/v3-11-flujo-catalogo-editor-carrito/{requirement.md, atdd.md, implementation-plan.md, walkthrough.md}`
  - `src/main/resources/templates/componentes/modal-detalle-producto.html` & `src/main/resources/static/js/modulos/detalle-producto.js`
    - For `FISICO_PERSONALIZADO`: the customer selects Color, Size, Printing Technique (`SUBLIMACION` / `DTF`), optional initial print size, and Quantity, and clicks **`"Diseñar prenda en el Editor"`**.
    - Save draft in `sessionStorage.setItem('mz_editor_draft', JSON.stringify(draft))` instead of prematurely inserting an unfinished item into `mz_cart`, and navigate to `/editor?mode=draft` (while also supporting `/editor?item=<cartItemId>` when re-editing an existing cart item from `/carrito`).
  - `src/main/resources/templates/tienda/editor-diseno.html` & `src/main/resources/static/js/editor-diseno.js`
    - Provide two primary save buttons in `.editor-footer`:
      1. **`#btnGuardarYSeguir` (`"Guardar y Seguir Comprando"`)**: Uploads image(s) to `POST /api/publico/disenos/upload` (or `/upload-doble` when `requiereAmbosLados === true`), reads `{ storageKey, nombreOriginal, contentType, tamanoBytes }`, commits the finalized item into `mz_cart` (`CarritoEstado`), clears `mz_editor_draft`, and redirects to `/catalogo`.
      2. **`#btnGuardarEIrAlCarrito` (`"Guardar e Ir al Carrito"`)**: Performs the same upload + `mz_cart` commit, clears `mz_editor_draft`, and redirects to `/carrito`.
  - `src/main/resources/static/js/modulos/carrito-estado.js` & `src/main/resources/static/js/carrito.js`
    - Store `transformacion` metadata per side (`posXPct`, `posYPct`, `anguloGrados`, `anchoCm`, `altoCm`, `dpiCalculado`) and composite mockup preview (`previewDataUrl`).
    - Display the customized garment thumbnail, print size badge (`medidaCm`), and a `"✏️ Editar diseño"` button in `/carrito`.
    - Ensure clicking `+` or `-` in `/carrito` increments/decrements `cantidad` for that exact customized garment + design and triggers `sincronizarPreciosConBackend()` ($Q_{\text{sub}}$ volume pricing).
- **STOP GATE M11:** Run `./mvnw.cmd test`, generate `walkthrough.md`, and **STOP to request user confirmation before starting `M12`**.

---

### Module `M12`: Print Placement Persistence (Flyway `V6`) & Workshop Queue Integration (`M07`)
- **Module Slug:** `docs/requirements/v3-12-persistencia-posicion-taller-v6/`
- **Goal:** Persist the exact normalized placement coordinates (`pos_x_pct`, `pos_y_pct`), rotation angle (`angulo_grados`), physical dimensions (`ancho_cm`, `alto_cm`), and calculated DPI (`dpi_calculado`) in MySQL (`detalle_pedido_archivos`) during checkout so the Workshop operator (`M07`) sees exact production instructions.
- **Files to Modify / Create:**
  - `docs/requirements/v3-12-persistencia-posicion-taller-v6/{requirement.md, atdd.md, implementation-plan.md, walkthrough.md}`
  - `src/main/resources/db/migraciones/V6__m12_editor_geometria_estampa.sql`:
    ```sql
    ALTER TABLE detalle_pedido_archivos
        ADD COLUMN pos_x_pct DECIMAL(6,2) NULL,
        ADD COLUMN pos_y_pct DECIMAL(6,2) NULL,
        ADD COLUMN angulo_grados DECIMAL(6,2) NULL DEFAULT 0.00,
        ADD COLUMN ancho_cm DECIMAL(6,2) NULL,
        ADD COLUMN alto_cm DECIMAL(6,2) NULL,
        ADD COLUMN dpi_calculado INT NULL;
    ```
  - `src/main/java/com/analista/mzsublimaciones/Model/DetallePedidoArchivo.java`
  - `src/main/java/com/analista/mzsublimaciones/Dto/checkout/CheckoutArchivoRequest.java`
  - `src/main/java/com/analista/mzsublimaciones/Service/CheckoutOnlineService.java`
  - `src/main/java/com/analista/mzsublimaciones/Dto/taller/TallerArchivoDto.java` & `src/main/java/com/analista/mzsublimaciones/Service/TallerPedidoService.java`
  - Unit & Controller AAA tests in `CheckoutOnlineServiceTest.java` and `TallerPedidoServiceTest.java`.
- **STOP GATE M12:** Run `./mvnw.cmd test`, generate `walkthrough.md`, and **STOP to request user confirmation before starting `M13`**.

---

### Module `M13`: Responsive Touch/Keyboard UX, Accessibility & Full E2E Regression Suite
- **Module Slug:** `docs/requirements/v3-13-verificacion-e2e-responsive-editor/`
- **Goal:** Ensure seamless mobile touch operation and keyboard accessibility (Arrow keys for fine 2px movement, Shift+Arrow for 10px movement, accessible rotation controls when Fabric's top `mtr` handle is small on mobile screens), complete full regression verification, and close out the v3.2 roadmap.
- **Files to Modify / Create:**
  - `docs/requirements/v3-13-verificacion-e2e-responsive-editor/{requirement.md, atdd.md, implementation-plan.md, walkthrough.md}`
  - `src/main/resources/static/js/editor-diseno.js` & `src/main/resources/static/css/editor-diseno.css` (touch-friendly `cornerSize`, keyboard nudge listener, responsive layout on `< 768px` viewports).
  - `docs/ROADMAP-MODULOS-MVP-V3.md` (mark `M10`–`M13` complete).
- **STOP GATE M13:** Run `./mvnw.cmd test` and present final v3.2 closure report.
