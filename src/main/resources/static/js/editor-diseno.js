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

    const dialog = document.getElementById('editorDialog');
    if (!dialog) return; // Si no estamos en la página del carrito/tienda, salir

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
        if (!canvas) {
            canvas = new fabric.Canvas('editorCanvas', {
                width: 500, // Escala de visualización
                height: 500,
                preserveObjectStacking: true
            });
            
            // Personalizar controles de Fabric
            fabric.Object.prototype.set({
                transparentCorners: false,
                cornerColor: '#0c8e76',
                cornerStrokeColor: '#096e5b',
                borderColor: '#0c8e76',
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
        // opciones puede ser un string (tipoProducto) por compatibilidad o un objeto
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
        if (showApplyToAll) {
            opcionesMultiples.style.display = 'block';
            chkAplicarATodos.checked = false;
        } else {
            opcionesMultiples.style.display = 'none';
        }

        dialog.showModal();
        initCanvas();
        
        // Limpiar lienzo previo
        canvas.clear();
        currentImage = null;
        qualityBadge.innerHTML = 'Sube una imagen para analizar su calidad de impresión';
        qualityBadge.className = 'quality-badge';
        inputFile.value = '';

        // Cargar fondo (mockup)
        fabric.Image.fromURL(currentConfig.imagen, function(img) {
            // Escalar mockup para que encaje en 500x500 (resolución base 1024)
            const scale = 500 / 1024;
            img.set({
                scaleX: scale,
                scaleY: scale,
                originX: 'left',
                originY: 'top',
                selectable: false,
                evented: false
            });
            canvas.setBackgroundImage(img, canvas.renderAll.bind(canvas));
            
            // Dibujar zona imprimible como guía visual punteada
            const zonaVisual = new fabric.Rect({
                left: currentConfig.zona.x * scale,
                top: currentConfig.zona.y * scale,
                width: currentConfig.zona.w * scale,
                height: currentConfig.zona.h * scale,
                fill: 'transparent',
                stroke: 'rgba(12, 142, 118, 0.5)',
                strokeWidth: 2,
                strokeDashArray: [5, 5],
                selectable: false,
                evented: false
            });
            canvas.add(zonaVisual);
        });
    };

    // Cerrar dialog (light dismiss)
    dialog.addEventListener('click', (e) => {
        if (e.target === dialog) {
            dialog.close();
        }
    });

    btnCerrar.addEventListener('click', () => dialog.close());

    dialog.addEventListener('close', () => {
        // Restaurar modo SPA normal al cerrar
        const header = document.querySelector('.site-header');
        if(header && header.style.display === 'none') {
            header.style.display = '';
            document.querySelector('main').style.display = '';
            document.querySelector('.site-footer').style.display = '';
            history.pushState(null, '', '/');
        }
    });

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
            
            dialog.close();
        } catch(e) {
            console.error(e);
            alert('Hubo un error al guardar el diseño. Intenta de nuevo.');
        } finally {
            btnGuardar.disabled = false;
            btnGuardar.textContent = 'Guardar Diseño';
        }
    });
});
