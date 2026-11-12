# Requerimiento de Negocio — [WEB-03] Carga, Validación y Limpieza de Archivos de Diseño

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[WEB-03] Carga de archivos de diseño para personalización` |
| **Roles Autorizados** | Público / `ADMIN` / `EMPLEADO` |
| **Módulo Funcional** | Editor de Diseños y Almacenamiento Seguro |

---

## 2. Historia de Usuario Original

> **Como** Cliente o Empleado de MZ Sublimaciones,  
> **necesito** validar los archivos de diseño adjuntos (PNG, JPEG y PDF reales por encabezados mágicos), almacenarlos con claves seguras, permitir su descarga para edición y purgar automáticamente los diseños expirados después de 7 días de producción,  
> **para** prevenir archivos corruptos/maliciosos y evitar el agotamiento del almacenamiento del servidor.

---

## 3. Criterios de Aceptación y Reglas de Negocio

1. **CA-01 (Validación Real de Imágenes PNG/JPEG):** Validar firmas mágicas, dimensiones y sanitizar el nombre de archivo antes de persistirlo en `DisenoStorage`.
2. **CA-02 (Soporte PDF Vectorial):** Admitir archivos PDF con encabezado mágico `%PDF-` retornando clave segura y metadata.
3. **CA-03 (Descarga por Clave):** `GET /api/disenos/{clave}` debe retornar `200 OK` con bytes y `Content-Type` correcto cuando existe, `404 Not Found` cuando no existe y `400 Bad Request` ante claves con *path traversal* (`../`).
4. **CA-04 (Limpieza Automática +7 Días):** Purgar archivos físicos expirados conservando la metadata (`claveAlmacenamiento = null`, `disponible = false`) y limpiar `fotoDiseno` heredada en pedidos con más de 7 días en producción.
5. **RN-01 (Rechazo por Encabezado Inválido):** Todo archivo cuya firma mágica no corresponda a PNG, JPEG o PDF válido debe rechazarse con `ResponseStatusException(HttpStatus.BAD_REQUEST, "Los diseños deben ser archivos PNG, JPEG o PDF válidos.")`.
