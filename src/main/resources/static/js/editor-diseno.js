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

    let canvas = null;
    let currentImage = null;
    let currentConfig = null;
    let currentCallback = null;

    const btnCerrar = document.getElementById('btnCerrarEditor');
    const btnGuardar = document.getElementById('btnGuardarDiseno');
    const btnCentrar = document.getElementById('btnCentrar');
    const btnAjustar = document.getElementById('btnAjustar');
    const btnEliminar = document.getElementById('btnEliminar');
    const inputFile = document.getElementById('editorFileInput');
    const qualityBadge = document.getElementById('qualityBadge');
    const opcionesMultiples = document.getElementById('editorOpcionesMultiples');
    const chkAplicarATodos = document.getElementById('chkAplicarATodos');

    // Inicializar Fabric canvas
    function initCanvas() {
        if (!canvas && document.getElementById('editorCanvas')) {
            canvas = new fabric.Canvas('editorCanvas', {
                width: 500, // Escala de visualización
                height: 500,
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

            // Evento para actualizar calidad al escalar
            canvas.on('object:scaling', checkQuality);
            canvas.on('object:modified', checkQuality);
        }
    }

    // Método global para abrir el editor
    window.abrirEditorDiseno = function(opciones, callback) {
        let tipoProducto = typeof opciones === 'string' ? opciones : opciones.productoNombre;
        let cara = typeof opciones === 'object' ? (opciones.cara || 'FRENTE') : 'FRENTE';
        let showApplyToAll = typeof opciones === 'object' ? (opciones.mostrarOpcionMultiples || false) : false;

        const esRemera = tipoProducto.toLowerCase().includes('remera');
        let tipo = 'TAZA';
        if (esRemera) {
            tipo = cara === 'ESPALDA' ? 'REMERA_ESPALDA' : 'REMERA_FRENTE';
        }
        currentConfig = MOCKUPS_CONFIG[tipo] || MOCKUPS_CONFIG.TAZA;
        currentCallback = callback;
        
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
        currentImage = null;
        qualityBadge.innerHTML = 'Sube una imagen para analizar su calidad de impresión';
        qualityBadge.className = 'quality-badge';
        inputFile.value = '';

        // Cargar fondo (preview guardado, foto específica de la variante, o mockup base)
        const previewUrl = typeof opciones === 'object' ? opciones.preview : null;
        let imageUrl = previewUrl;
        if (!imageUrl) {
            imageUrl = (typeof opciones === 'object' && opciones.fotoVariante)
                ? opciones.fotoVariante
                : currentConfig.imagen;
        }
        
        fabric.Image.fromURL(imageUrl, function(img) {
            if (!img) return; // fail safe
            
            // Escalar mockup para que encaje en 500x500 (resolución base 1024)
            const scale = 500 / 1024;
            img.set({
                scaleX: previewUrl ? 1 : scale,
                scaleY: previewUrl ? 1 : scale,
                originX: 'left',
                originY: 'top',
                selectable: false,
                evented: false
            });
            canvas.setBackgroundImage(img, canvas.renderAll.bind(canvas));
            
            if (!previewUrl) {
                // Solo dibujar la guía si es el mockup limpio
                const zonaVisual = new fabric.Rect({
                    left: currentConfig.zona.x * scale,
                    top: currentConfig.zona.y * scale,
                    width: currentConfig.zona.w * scale,
                    height: currentConfig.zona.h * scale,
                    fill: 'transparent',
                    stroke: 'rgba(14, 90, 107, 0.6)',
                    strokeWidth: 2,
                    strokeDashArray: [5, 5],
                    selectable: false,
                    evented: false
                });
                canvas.add(zonaVisual);
            }
        });
    };

    // Cerrar editor manejado por editor.html
    // Ya no dependemos de dialog ni de history.pushState en este script


    // Subir imagen
    inputFile.addEventListener('change', function(e) {
        const file = e.target.files[0];
        if (!file) return;

        const reader = new FileReader();
        reader.onload = function(f) {
            const data = f.target.result;
            fabric.Image.fromURL(data, function(img) {
                // Eliminar imagen anterior si hay
                if (currentImage) {
                    canvas.remove(currentImage);
                }

                currentImage = img;
                
                // Guardar dimensiones originales
                currentImage.originalW = img.width;
                currentImage.originalH = img.height;

                const mockupScale = 500 / 1024;
                const zonaW = currentConfig.zona.w * mockupScale;
                const zonaH = currentConfig.zona.h * mockupScale;

                // Ajustar escala para que encaje en la zona imprimible
                const scale = Math.min(zonaW / img.width, zonaH / img.height) * 0.9;
                
                img.set({
                    scaleX: scale,
                    scaleY: scale,
                    left: (currentConfig.zona.x * mockupScale) + (zonaW / 2),
                    top: (currentConfig.zona.y * mockupScale) + (zonaH / 2),
                    originX: 'center',
                    originY: 'center'
                });

                canvas.add(img);
                canvas.setActiveObject(img);
                canvas.renderAll();
                
                checkQuality();
            });
        };
        reader.readAsDataURL(file);
    });

    // Validar calidad (DPI)
    function checkQuality() {
        if (!currentImage) return;

        const mockupScale = 500 / 1024;
        const widthOnCanvas = currentImage.getScaledWidth();
        const zonaWOnCanvas = currentConfig.zona.w * mockupScale;
        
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
    btnCentrar.addEventListener('click', () => {
        if (!currentImage) return;
        const mockupScale = 500 / 1024;
        currentImage.set({
            left: (currentConfig.zona.x * mockupScale) + ((currentConfig.zona.w * mockupScale) / 2),
            top: (currentConfig.zona.y * mockupScale) + ((currentConfig.zona.h * mockupScale) / 2),
        });
        currentImage.setCoords();
        canvas.renderAll();
    });

    btnAjustar.addEventListener('click', () => {
        if (!currentImage) return;
        const mockupScale = 500 / 1024;
        const zonaW = currentConfig.zona.w * mockupScale;
        const zonaH = currentConfig.zona.h * mockupScale;
        
        const scale = Math.min(zonaW / currentImage.originalW, zonaH / currentImage.originalH) * 0.95;
        currentImage.set({
            scaleX: scale,
            scaleY: scale,
            left: (currentConfig.zona.x * mockupScale) + (zonaW / 2),
            top: (currentConfig.zona.y * mockupScale) + (zonaH / 2)
        });
        currentImage.setCoords();
        canvas.renderAll();
        checkQuality();
    });

    btnEliminar.addEventListener('click', () => {
        if (!currentImage) return;
        canvas.remove(currentImage);
        currentImage = null;
        inputFile.value = '';
        qualityBadge.innerHTML = 'Sube una imagen para analizar su calidad de impresión';
        qualityBadge.className = 'quality-badge';
    });

    // Guardar
    btnGuardar.addEventListener('click', async () => {
        if (!currentImage) {
            alert('Debes subir una imagen para el diseño.');
            return;
        }

        // Remover selección para la foto final
        canvas.discardActiveObject();
        canvas.renderAll();

        // Generar preview en DataURL (base64)
        const previewDataUrl = canvas.toDataURL({
            format: 'jpeg',
            quality: 0.8
        });

        // Subir archivo al backend
        const file = inputFile.files[0];
        if(!file) {
            alert('No se encontró el archivo original.');
            return;
        }
        
        btnGuardar.disabled = true;
        btnGuardar.textContent = 'Guardando...';

        try {
            const formData = new FormData();
            formData.append('file', file);
            
            const uploadRes = await fetch('/api/publico/disenos/upload', {
                method: 'POST',
                body: formData
            });
            
            if(!uploadRes.ok) throw new Error('Error al subir diseño');
            
            const uploadData = await uploadRes.json();

            // Enviar resultados al script de carrito
            if (currentCallback) {
                // Recalcular el DPI final para enviarlo
                const mockupScale = 500 / 1024;
                const percentageOfZona = currentImage.getScaledWidth() / (currentConfig.zona.w * mockupScale);
                const actualWidthInches = (currentConfig.cmAncho * percentageOfZona) / 2.54;
                const dpi = Math.round(currentImage.originalW / actualWidthInches);
                
                currentCallback({
                    archivoClave: uploadData.clave,
                    archivoNombre: uploadData.nombre,
                    preview: previewDataUrl,
                    dpi: dpi,
                    aplicarATodos: chkAplicarATodos ? chkAplicarATodos.checked : false,
                    transform: {
                        left: currentImage.left,
                        top: currentImage.top,
                        scaleX: currentImage.scaleX,
                        scaleY: currentImage.scaleY,
                        angle: currentImage.angle
                    }
                });
            }
        } catch(e) {
            console.error(e);
            alert('Hubo un error al guardar el diseño. Intenta de nuevo.');
        } finally {
            btnGuardar.disabled = false;
            btnGuardar.textContent = 'Guardar Diseño';
        }
    });

    // Inicialización de la página del editor cuando estamos en /editor
    function initEditorPage() {
        if (!document.getElementById('editorCanvas')) return;

        const urlParams = new URLSearchParams(window.location.search);
        const cartItemId = urlParams.get('item');
        const cara = urlParams.get('cara') || 'FRENTE';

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

        if (inputFile) {
            inputFile.addEventListener('change', () => {
                window.hasUnsavedChanges = true;
            });
        }

        const esRemera = (item.nombre || '').toLowerCase().includes('remera');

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

        const tabsContainer = document.getElementById('editorTabs');
        if (esRemera && tabsContainer) {
            tabsContainer.style.display = 'flex';
            tabsContainer.querySelectorAll('.tab-btn').forEach(btn => {
                const isActive = btn.dataset.cara === cara;
                btn.classList.toggle('active', isActive);
                btn.setAttribute('aria-selected', String(isActive));

                btn.addEventListener('click', e => {
                    e.preventDefault();
                    if (btn.dataset.cara === cara) return;

                    if (window.hasUnsavedChanges) {
                        const continuar = window.confirm(
                            'Tenés un diseño sin guardar en esta cara. Hacé clic en "Guardar diseño actual" antes de cambiar de pestaña, o perderás la imagen. ¿Querés cambiar de pestaña de todas formas?'
                        );
                        if (!continuar) return;
                    }

                    window.location.href = `/editor?item=${encodeURIComponent(cartItemId || '')}&cara=${encodeURIComponent(btn.dataset.cara)}`;
                });
            });
        }

        const propArchivoClave = esRemera ? (cara === 'ESPALDA' ? 'archivoClaveEspalda' : 'archivoClaveFrente') : 'archivoClave';
        const propArchivoNombre = esRemera ? (cara === 'ESPALDA' ? 'archivoNombreEspalda' : 'archivoNombreFrente') : 'archivoNombre';
        const propPreview = esRemera ? (cara === 'ESPALDA' ? 'previewEspalda' : 'previewFrente') : 'preview';
        const propTransform = esRemera ? (cara === 'ESPALDA' ? 'transformDataEspalda' : 'transformDataFrente') : 'transformData';
        const propDpi = esRemera ? (cara === 'ESPALDA' ? 'dpiEspalda' : 'dpiFrente') : 'dpi';

        window.abrirEditorDiseno({
            productoNombre: item.nombre,
            mostrarOpcionMultiples: item.cantidad > 1,
            cara,
            color: item.color,
            fotoVariante: item.foto,
            preview: item.unidades?.[0]?.[propPreview]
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

            localStorage.setItem('mz_cart', JSON.stringify(cartItems));

            const toast = document.getElementById('toast');
            if (toast) {
                toast.textContent = `¡Diseño de ${cara.toLowerCase()} guardado con éxito!`;
                toast.className = 'toast is-visible';
                setTimeout(() => { toast.className = 'toast'; }, 3000);
            }

            window.hasUnsavedChanges = false;
        });

        if (btnCerrar) {
            btnCerrar.addEventListener('click', () => {
                if (cartItemId) {
                    cartItems = cartItems.filter(i => i.cartItemId !== cartItemId);
                    localStorage.setItem('mz_cart', JSON.stringify(cartItems));
                }
                window.location.href = '/catalogo-personalizado';
            });
        }
    }

    initEditorPage();
});
