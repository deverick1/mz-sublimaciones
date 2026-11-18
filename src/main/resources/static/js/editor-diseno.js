document.addEventListener('DOMContentLoaded', () => {
    // Configuración de los mockups (resolución original 1024x1024)
    const MOCKUPS_CONFIG = {
        TAZA: {
            imagen: '/img/mockups/taza.jpg',
            // Zona imprimible estimada en la taza (frente)
            zona: { x: 230, y: 200, w: 560, h: 620 },
            cmAncho: 10, // Mitad de la taza (frente) aprox 10cm
            cmAlto: 9
        },
        REMERA_FRENTE: {
            imagen: '/img/mockups/remera.jpg',
            zona: { x: 300, y: 250, w: 424, h: 530 },
            cmAncho: 28,
            cmAlto: 35
        },
        REMERA_ESPALDA: {
            imagen: '/img/mockups/remera_espalda.jpg',
            zona: { x: 300, y: 250, w: 424, h: 530 },
            cmAncho: 28,
            cmAlto: 35
        }
    };

    const LOGICAL_CANVAS_SIZE = 500;
    const MOCKUP_BASE_SIZE = 1024;
    const MOCKUP_SCALE = LOGICAL_CANVAS_SIZE / MOCKUP_BASE_SIZE;

    let canvas = null;
    let zonaVisual = null;
    let currentImage = null;
    let currentConfig = null;
    let currentCallback = null;
    let currentArchivoClave = null;
    let currentArchivoNombre = null;

    const btnCerrar = document.getElementById('btnCerrarEditor');
    const btnGuardar = document.getElementById('btnGuardarDiseno');
    const btnCentrar = document.getElementById('btnCentrar');
    const btnAjustar = document.getElementById('btnAjustar');
    const btnEliminar = document.getElementById('btnEliminar');
    const inputFile = document.getElementById('editorFileInput');
    const qualityBadge = document.getElementById('qualityBadge');
    const opcionesMultiples = document.getElementById('editorOpcionesMultiples');
    const chkAplicarATodos = document.getElementById('chkAplicarATodos');

    function ajustarCanvasResponsive() {
        if (!canvas) return;
        const container = document.querySelector('.editor-canvas-container') || document.querySelector('.canvas-wrapper');
        const rawWidth = container && container.clientWidth ? container.clientWidth - 32 : (window.innerWidth || LOGICAL_CANVAS_SIZE);
        const rawHeight = container && container.clientHeight ? container.clientHeight - 32 : rawWidth;
        const available = Math.min(rawWidth, rawHeight > 0 ? rawHeight : rawWidth);
        const targetSize = Math.max(240, Math.min(LOGICAL_CANVAS_SIZE, available));

        if (typeof canvas.setDimensions === 'function') {
            canvas.setDimensions(
                { width: `${targetSize}px`, height: `${targetSize}px` },
                { cssOnly: true }
            );
        }
    }

    // Inicializar Fabric canvas
    function initCanvas() {
        if (!canvas && document.getElementById('editorCanvas')) {
            canvas = new fabric.Canvas('editorCanvas', {
                width: LOGICAL_CANVAS_SIZE,
                height: LOGICAL_CANVAS_SIZE,
                preserveObjectStacking: true
            });

            // Personalizar controles de Fabric
            fabric.Object.prototype.set({
                transparentCorners: false,
                cornerColor: '#0E5A6B',
                cornerStrokeColor: '#0E5A6B',
                borderColor: '#0E5A6B',
                cornerSize: 12,
                padding: 10,
                cornerStyle: 'circle'
            });

            // Eventos para actualizar calidad y detectar cambios
            canvas.on('object:scaling', () => {
                window.hasUnsavedChanges = true;
                checkQuality();
            });
            canvas.on('object:modified', () => {
                window.hasUnsavedChanges = true;
                checkQuality();
            });

            ajustarCanvasResponsive();
            window.addEventListener('resize', ajustarCanvasResponsive);
        } else if (canvas) {
            ajustarCanvasResponsive();
        }
    }

    function crearClipPathZona() {
        return new fabric.Rect({
            left: currentConfig.zona.x * MOCKUP_SCALE,
            top: currentConfig.zona.y * MOCKUP_SCALE,
            width: currentConfig.zona.w * MOCKUP_SCALE,
            height: currentConfig.zona.h * MOCKUP_SCALE,
            originX: 'left',
            originY: 'top',
            absolutePositioned: true
        });
    }

    function parseTransform(rawTransform) {
        if (!rawTransform) return null;
        if (typeof rawTransform === 'object') return rawTransform;
        if (typeof rawTransform === 'string') {
            try {
                return JSON.parse(rawTransform);
            } catch (e) {
                return null;
            }
        }
        return null;
    }

    function colocarImagenEnCanvas(img, savedTransform) {
        if (!img || !canvas || !currentConfig) return;

        if (currentImage) {
            canvas.remove(currentImage);
        }

        currentImage = img;
        currentImage.originalW = img.width;
        currentImage.originalH = img.height;

        const zonaW = currentConfig.zona.w * MOCKUP_SCALE;
        const zonaH = currentConfig.zona.h * MOCKUP_SCALE;
        const defaultScale = Math.min(zonaW / img.width, zonaH / img.height) * 0.9;
        const defaultLeft = (currentConfig.zona.x * MOCKUP_SCALE) + (zonaW / 2);
        const defaultTop = (currentConfig.zona.y * MOCKUP_SCALE) + (zonaH / 2);

        const parsed = parseTransform(savedTransform);

        img.set({
            scaleX: parsed && typeof parsed.scaleX === 'number' ? parsed.scaleX : defaultScale,
            scaleY: parsed && typeof parsed.scaleY === 'number' ? parsed.scaleY : defaultScale,
            left: parsed && typeof parsed.left === 'number' ? parsed.left : defaultLeft,
            top: parsed && typeof parsed.top === 'number' ? parsed.top : defaultTop,
            angle: parsed && typeof parsed.angle === 'number' ? parsed.angle : 0,
            originX: 'center',
            originY: 'center',
            clipPath: crearClipPathZona()
        });

        canvas.add(img);
        canvas.setActiveObject(img);
        canvas.renderAll();

        checkQuality();
    }

    // Método global para abrir el editor
    window.abrirEditorDiseno = function(opciones, callback) {
        const opts = typeof opciones === 'object' && opciones !== null ? opciones : { productoNombre: String(opciones || '') };
        const tipoProducto = opts.productoNombre || '';
        const cara = opts.cara || 'FRENTE';
        const showApplyToAll = Boolean(opts.mostrarOpcionMultiples);

        const esRemera = Boolean(opts.remera || tipoProducto.toLowerCase().includes('remera'));
        let tipo = 'TAZA';
        if (esRemera) {
            tipo = cara === 'ESPALDA' ? 'REMERA_ESPALDA' : 'REMERA_FRENTE';
        }
        currentConfig = MOCKUPS_CONFIG[tipo] || MOCKUPS_CONFIG.TAZA;
        currentCallback = callback;
        currentArchivoClave = opts.archivoClave || null;
        currentArchivoNombre = opts.archivoNombre || null;

        // Controlar checkbox de aplicar a todos
        if (showApplyToAll && opcionesMultiples) {
            opcionesMultiples.style.display = 'block';
            if (chkAplicarATodos) chkAplicarATodos.checked = false;
        } else if (opcionesMultiples) {
            opcionesMultiples.style.display = 'none';
        }

        initCanvas();

        // Limpiar lienzo previo
        canvas.clear();
        zonaVisual = null;
        currentImage = null;
        if (qualityBadge) {
            qualityBadge.innerHTML = 'Sube una imagen para analizar su calidad de impresión';
            qualityBadge.className = 'quality-badge';
        }
        if (inputFile) {
            inputFile.value = '';
        }

        // Siempre cargar el molde plano por defecto (no usar la imagen de variación de color)
        const mockupUrl = currentConfig.imagen;

        fabric.Image.fromURL(mockupUrl, function(img) {
            if (!img) return;

            img.set({
                scaleX: MOCKUP_SCALE,
                scaleY: MOCKUP_SCALE,
                originX: 'left',
                originY: 'top',
                selectable: false,
                evented: false
            });
            canvas.setBackgroundImage(img, canvas.renderAll.bind(canvas));

            // Dibujar siempre la guía del área imprimible sobre el mockup
            zonaVisual = new fabric.Rect({
                left: currentConfig.zona.x * MOCKUP_SCALE,
                top: currentConfig.zona.y * MOCKUP_SCALE,
                width: currentConfig.zona.w * MOCKUP_SCALE,
                height: currentConfig.zona.h * MOCKUP_SCALE,
                fill: 'transparent',
                stroke: 'rgba(14, 90, 107, 0.6)',
                strokeWidth: 2,
                strokeDashArray: [5, 5],
                selectable: false,
                evented: false
            });
            canvas.add(zonaVisual);

            // Si ya existe un diseño guardado para esta cara, restaurarlo como objeto editable
            const disenoGuardadoUrl = opts.disenoUrl || (currentArchivoClave ? `/api/publico/disenos/${encodeURIComponent(currentArchivoClave)}` : null);
            if (disenoGuardadoUrl) {
                fabric.Image.fromURL(disenoGuardadoUrl, function(disenoImg) {
                    if (!disenoImg) return;
                    colocarImagenEnCanvas(disenoImg, opts.transform);
                });
            }
        });
    };

    // Subir imagen nueva desde archivo local
    if (inputFile) {
        inputFile.addEventListener('change', function(e) {
            const file = e.target.files[0];
            if (!file) return;

            const reader = new FileReader();
            reader.onload = function(f) {
                const data = f.target.result;
                fabric.Image.fromURL(data, function(img) {
                    colocarImagenEnCanvas(img, null);
                    window.hasUnsavedChanges = true;
                });
            };
            reader.readAsDataURL(file);
        });
    }

    // Validar calidad (DPI)
    function checkQuality() {
        if (!currentImage || !qualityBadge) return;

        const widthOnCanvas = currentImage.getScaledWidth();
        const zonaWOnCanvas = currentConfig.zona.w * MOCKUP_SCALE;

        // Porcentaje que ocupa el diseño respecto al ancho de la zona imprimible
        const percentageOfZona = widthOnCanvas / zonaWOnCanvas;

        // Tamaño físico impreso en cm
        const actualWidthCm = currentConfig.cmAncho * percentageOfZona;

        // A pulgadas (1 pulgada = 2.54 cm)
        const actualWidthInches = actualWidthCm / 2.54;

        // Calculamos DPI: píxeles reales divididos por pulgadas reales
        const dpi = Math.round(currentImage.originalW / actualWidthInches);

        let clase, texto;
        if (dpi < 120) {
            clase = 'baja';
            texto = `⚠️ Calidad baja (${dpi} DPI) - Puede verse pixelado en la impresión`;
        } else if (dpi < 250) {
            clase = 'buena';
            texto = `👍 Calidad buena (${dpi} DPI)`;
        } else {
            clase = 'excelente';
            texto = `✨ Calidad excelente (${dpi} DPI)`;
        }

        qualityBadge.className = `quality-badge ${clase}`;
        qualityBadge.innerHTML = texto;
    }

    // Controles de posición
    if (btnCentrar) {
        btnCentrar.addEventListener('click', () => {
            if (!currentImage) return;
            currentImage.set({
                left: (currentConfig.zona.x * MOCKUP_SCALE) + ((currentConfig.zona.w * MOCKUP_SCALE) / 2),
                top: (currentConfig.zona.y * MOCKUP_SCALE) + ((currentConfig.zona.h * MOCKUP_SCALE) / 2)
            });
            currentImage.setCoords();
            canvas.renderAll();
            window.hasUnsavedChanges = true;
        });
    }

    if (btnAjustar) {
        btnAjustar.addEventListener('click', () => {
            if (!currentImage) return;
            const zonaW = currentConfig.zona.w * MOCKUP_SCALE;
            const zonaH = currentConfig.zona.h * MOCKUP_SCALE;

            const scale = Math.min(zonaW / currentImage.originalW, zonaH / currentImage.originalH) * 0.95;
            currentImage.set({
                scaleX: scale,
                scaleY: scale,
                left: (currentConfig.zona.x * MOCKUP_SCALE) + (zonaW / 2),
                top: (currentConfig.zona.y * MOCKUP_SCALE) + (zonaH / 2)
            });
            currentImage.setCoords();
            canvas.renderAll();
            checkQuality();
            window.hasUnsavedChanges = true;
        });
    }

    if (btnEliminar) {
        btnEliminar.addEventListener('click', () => {
            if (!currentImage) return;
            canvas.remove(currentImage);
            currentImage = null;
            currentArchivoClave = null;
            currentArchivoNombre = null;
            if (inputFile) inputFile.value = '';
            if (qualityBadge) {
                qualityBadge.innerHTML = 'Sube una imagen para analizar su calidad de impresión';
                qualityBadge.className = 'quality-badge';
            }
            window.hasUnsavedChanges = true;
        });
    }

    function exportarPreviewSinGuia() {
        canvas.discardActiveObject();
        if (zonaVisual) {
            zonaVisual.set({ visible: false });
        }
        canvas.renderAll();

        const previewDataUrl = canvas.toDataURL({
            format: 'jpeg',
            quality: 0.7,
            multiplier: 0.4
        });

        if (zonaVisual) {
            zonaVisual.set({ visible: true });
        }
        canvas.renderAll();
        return previewDataUrl;
    }

    // Guardar
    if (btnGuardar) {
        btnGuardar.addEventListener('click', async () => {
            if (!currentImage) {
                alert('Debes subir una imagen para el diseño.');
                return;
            }

            const file = inputFile && inputFile.files ? inputFile.files[0] : null;
            if (!file && !currentArchivoClave) {
                alert('No se encontró el archivo original.');
                return;
            }

            const previewDataUrl = exportarPreviewSinGuia();

            btnGuardar.disabled = true;
            btnGuardar.textContent = 'Guardando...';

            try {
                let claveFinal = currentArchivoClave;
                let nombreFinal = currentArchivoNombre || 'diseno.png';

                if (file) {
                    const formData = new FormData();
                    formData.append('file', file);

                    const uploadRes = await fetch('/api/publico/disenos/upload', {
                        method: 'POST',
                        body: formData
                    });

                    if (!uploadRes.ok) throw new Error('Error al subir diseño');

                    const uploadData = await uploadRes.json();
                    claveFinal = uploadData.clave;
                    nombreFinal = uploadData.nombre;
                    currentArchivoClave = claveFinal;
                    currentArchivoNombre = nombreFinal;
                }

                if (currentCallback) {
                    const percentageOfZona = currentImage.getScaledWidth() / (currentConfig.zona.w * MOCKUP_SCALE);
                    const actualWidthInches = (currentConfig.cmAncho * percentageOfZona) / 2.54;
                    const dpi = Math.round(currentImage.originalW / actualWidthInches);

                    currentCallback({
                        archivoClave: claveFinal,
                        archivoNombre: nombreFinal,
                        preview: previewDataUrl,
                        dpi: dpi,
                        aplicarATodos: chkAplicarATodos ? chkAplicarATodos.checked : false,
                        transform: {
                            left: currentImage.left,
                            top: currentImage.top,
                            scaleX: currentImage.scaleX,
                            scaleY: currentImage.scaleY,
                            angle: currentImage.angle || 0
                        }
                    });
                }
            } catch (e) {
                console.error(e);
                alert('Hubo un error al guardar el diseño. Intenta de nuevo.');
            } finally {
                btnGuardar.disabled = false;
                btnGuardar.textContent = 'Guardar diseño actual';
            }
        });
    }

    // Inicialización de la página del editor cuando estamos en /editor
    function initEditorPage() {
        if (!document.getElementById('editorCanvas')) return;

        const urlParams = new URLSearchParams(window.location.search);
        const cartItemId = urlParams.get('item');
        let caraActual = urlParams.get('cara') || 'FRENTE';

        const savedCart = localStorage.getItem('mz_cart');
        let cartItems = savedCart ? JSON.parse(savedCart) : [];
        let item = cartItems.find(i => i.cartItemId === cartItemId);

        if (!item) {
            alert('ATENCIÓN: No se encontró el producto en el carrito. Por favor, volvé a la tienda e intentá agregarlo de nuevo.');
            item = {
                cartItemId: 'mock',
                nombre: 'Remera (Modo Prueba)',
                cantidad: 1,
                unidades: [{}]
            };
        }

        window.hasUnsavedChanges = false;

        const esRemera = Boolean(item.remera || (item.nombre || '').toLowerCase().includes('remera'));
        const esTaza = Boolean(!esRemera && (item.taza || (item.nombre || '').toLowerCase().includes('taza')));

        const productTitleEl = document.getElementById('editorProductTitle');
        const productPriceEl = document.getElementById('editorProductPrice');
        const variantsBadgeEl = document.getElementById('editorProductVariantsBadge');

        if (productTitleEl) productTitleEl.textContent = item.nombre || 'Producto Personalizado';
        if (productPriceEl && item.precio) {
            productPriceEl.textContent = typeof window.money === 'function' ? window.money(item.precio) : `$${item.precio}`;
        }

        if (variantsBadgeEl) {
            variantsBadgeEl.innerHTML = '';
            if (item.color) {
                const colorBadge = document.createElement('span');
                colorBadge.className = 'editor-variant-badge';
                colorBadge.textContent = `Color: ${item.color}`;
                variantsBadgeEl.appendChild(colorBadge);
            }
            if (item.talle) {
                const talleBadge = document.createElement('span');
                talleBadge.className = 'editor-variant-badge';
                talleBadge.textContent = `${esRemera ? 'Talle: ' : 'Tamaño: '}${item.talle}`;
                variantsBadgeEl.appendChild(talleBadge);
            }
        }

        function obtenerPropsPorCara(cara) {
            return {
                propArchivoClave: esRemera ? (cara === 'ESPALDA' ? 'archivoClaveEspalda' : 'archivoClaveFrente') : 'archivoClave',
                propArchivoNombre: esRemera ? (cara === 'ESPALDA' ? 'archivoNombreEspalda' : 'archivoNombreFrente') : 'archivoNombre',
                propPreview: esRemera ? (cara === 'ESPALDA' ? 'previewEspalda' : 'previewFrente') : 'preview',
                propTransform: esRemera ? (cara === 'ESPALDA' ? 'transformDataEspalda' : 'transformDataFrente') : 'transformData',
                propDpi: esRemera ? (cara === 'ESPALDA' ? 'dpiEspalda' : 'dpiFrente') : 'dpi'
            };
        }

        const tabsContainer = document.getElementById('editorTabs');

        function actualizarEstadoTabs() {
            if (!tabsContainer) return;
            tabsContainer.querySelectorAll('.tab-btn').forEach(btn => {
                const isActive = btn.dataset.cara === caraActual;
                btn.classList.toggle('active', isActive);
                btn.setAttribute('aria-selected', String(isActive));
            });
        }

        function cargarCaraEnEditor(cara) {
            caraActual = cara;
            window.hasUnsavedChanges = false;
            actualizarEstadoTabs();

            const { propArchivoClave, propArchivoNombre, propPreview, propTransform, propDpi } = obtenerPropsPorCara(caraActual);
            const unidadBase = item.unidades?.[0] || {};

            window.abrirEditorDiseno({
                productoNombre: item.nombre,
                remera: esRemera,
                taza: esTaza,
                mostrarOpcionMultiples: item.cantidad > 1,
                cara: caraActual,
                color: item.color,
                fotoVariante: item.foto,
                archivoClave: unidadBase[propArchivoClave] || null,
                archivoNombre: unidadBase[propArchivoNombre] || null,
                transform: unidadBase[propTransform] || null,
                preview: unidadBase[propPreview] || null
            }, resultado => {
                const { archivoClave, archivoNombre } = resultado;
                const targetUnidades = resultado.aplicarATodos ? item.unidades : [item.unidades[0]];

                targetUnidades.forEach(u => {
                    if (archivoClave) {
                        u[propArchivoClave] = archivoClave;
                        u[propArchivoNombre] = archivoNombre;
                    }
                    u[propPreview] = resultado.preview;
                    u[propTransform] = JSON.stringify(resultado.transform);
                    u[propDpi] = resultado.dpi;
                });

                if (typeof window.saveCartToStorage === 'function') {
                    window.saveCartToStorage(cartItems);
                } else {
                    localStorage.setItem('mz_cart', JSON.stringify(cartItems));
                }

                const toast = document.getElementById('toast');
                if (toast) {
                    toast.textContent = `¡Diseño de ${caraActual.toLowerCase()} guardado con éxito!`;
                    toast.className = 'toast is-visible';
                    setTimeout(() => { toast.className = 'toast'; }, 3000);
                }

                window.hasUnsavedChanges = false;
            });
        }

        if (esRemera && tabsContainer) {
            tabsContainer.style.display = 'flex';
            tabsContainer.querySelectorAll('.tab-btn').forEach(btn => {
                btn.addEventListener('click', e => {
                    e.preventDefault();
                    const nuevaCara = btn.dataset.cara;
                    if (!nuevaCara || nuevaCara === caraActual) return;

                    if (window.hasUnsavedChanges) {
                        const continuar = window.confirm(
                            'Tenés un diseño sin guardar en esta cara. Hacé clic en "Guardar diseño actual" antes de cambiar de pestaña, o perderás los cambios. ¿Querés cambiar de pestaña de todas formas?'
                        );
                        if (!continuar) return;
                    }

                    const nuevaUrl = `/editor?item=${encodeURIComponent(cartItemId || '')}&cara=${encodeURIComponent(nuevaCara)}`;
                    if (window.history && typeof window.history.replaceState === 'function') {
                        window.history.replaceState({ cara: nuevaCara }, '', nuevaUrl);
                    }
                    cargarCaraEnEditor(nuevaCara);
                });
            });
        }

        cargarCaraEnEditor(caraActual);

        if (btnCerrar) {
            btnCerrar.addEventListener('click', () => {
                if (window.hasUnsavedChanges) {
                    const salir = window.confirm('Tenés cambios sin guardar en el diseño. ¿Querés salir del editor de todas formas?');
                    if (!salir) return;
                }
                const vinoDeCarrito = document.referrer && document.referrer.includes('/carrito');
                window.location.href = vinoDeCarrito ? '/carrito' : '/catalogo-personalizado';
            });
        }
    }

    initEditorPage();
});
