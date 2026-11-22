package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.PackDigitalAdminRequest;
import com.analista.mzsublimaciones.Dto.PackDigitalAdminResponse;
import com.analista.mzsublimaciones.Dto.ProductoAdminResponse;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

/**
 * Servicio administrativo exclusivo para gestión de Packs Digitales ({@link TipoProducto#DIGITAL_PACK}).
 * Valida magic bytes por streaming ({@code mark/reset}) sin cargar binarios completos en heap.
 */
@Service
public class PackDigitalAdminService {

    private static final String FOLDER_PACKS_DIGITALES = "packs-digitales";
    private static final String PRIVATE_PACKS_PREFIX = "private/packs-digitales/";
    private static final int HEADER_BUFFER_BYTES = 16;

    private final ProductoRepository productoRepository;
    private final ObjectStorageService objectStorageService;
    private final CatalogoProductoService catalogoProductoService;

    public PackDigitalAdminService(
            ProductoRepository productoRepository,
            ObjectStorageService objectStorageService,
            CatalogoProductoService catalogoProductoService
    ) {
        this.productoRepository = productoRepository;
        this.objectStorageService = objectStorageService;
        this.catalogoProductoService = catalogoProductoService;
    }

    @Transactional(readOnly = true)
    public List<PackDigitalAdminResponse> listarAdmin() {
        return productoRepository.findByTipoAndActivoTrueOrderByNombreAsc(TipoProducto.DIGITAL_PACK)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PackDigitalAdminResponse obtenerAdmin(Integer id) {
        return toResponse(buscarPackDigital(id));
    }

    @Transactional
    public PackDigitalAdminResponse crear(PackDigitalAdminRequest request) {
        validarRequest(request);
        if (Boolean.TRUE.equals(request.publicado())) {
            throw error(HttpStatus.CONFLICT, "No se puede publicar un pack digital sin archivo adjunto");
        }

        Producto pack = new Producto();
        aplicarCampos(pack, request);
        pack.setPublicado(false);
        pack.setActivo(true);
        return toResponse(productoRepository.save(pack));
    }

    @Transactional
    public PackDigitalAdminResponse actualizar(Integer id, PackDigitalAdminRequest request) {
        validarRequest(request);
        Producto pack = buscarPackDigital(id);
        if (Boolean.TRUE.equals(request.publicado()) && !tieneArchivoAdjunto(pack)) {
            throw error(HttpStatus.CONFLICT, "No se puede publicar un pack digital sin archivo adjunto");
        }

        aplicarCampos(pack, request);
        if (request.publicado() != null) {
            pack.setPublicado(request.publicado());
        }
        return toResponse(productoRepository.save(pack));
    }

    @Transactional
    public void desactivar(Integer id) {
        Producto pack = buscarPackDigital(id);
        pack.setActivo(false);
        pack.setPublicado(false);
        // Preserva archivoDigitalKey en storage para compradores históricos que ya saldaron el pack
        productoRepository.save(pack);
    }

    @Transactional
    public PackDigitalAdminResponse subirArchivo(Integer id, MultipartFile file) {
        Producto pack = buscarPackDigital(id);
        if (file == null || file.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El archivo del pack digital es obligatorio");
        }

        String extension = extraerExtensionPermitida(file.getOriginalFilename());
        String previousKey = pack.getArchivoDigitalKey();

        try (BufferedInputStream bufferedStream = new BufferedInputStream(file.getInputStream())) {
            String contentType = detectarMimeStreamingPorMagicBytes(bufferedStream, extension);
            String nombreSanitizado = sanitizarNombreArchivo(file.getOriginalFilename(), extension);

            ObjectUploadResult uploadResult = objectStorageService.upload(
                    StorageVisibility.PRIVATE,
                    FOLDER_PACKS_DIGITALES,
                    nombreSanitizado,
                    contentType,
                    bufferedStream,
                    file.getSize()
            );

            pack.setArchivoDigitalKey(uploadResult.key());
            pack.setArchivoDigitalNombre(nombreSanitizado);
            pack.setArchivoDigitalContentType(contentType);
            pack.setArchivoDigitalTamanoBytes(uploadResult.sizeBytes());
            Producto guardado = productoRepository.save(pack);

            eliminarArchivoPrevioSilenciosamente(previousKey, uploadResult.key());
            return toResponse(guardado);
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo almacenar el archivo del pack digital en Object Storage", ex);
        }
    }

    @Transactional
    public PackDigitalAdminResponse subirPortada(Integer id, MultipartFile file) {
        Producto pack = buscarPackDigital(id);
        ProductoAdminResponse updated = catalogoProductoService.actualizarPortada(pack.getId(), file);
        Producto recargado = buscarPackDigital(updated.id());
        return toResponse(recargado);
    }

    private void validarRequest(PackDigitalAdminRequest request) {
        if (request == null || request.nombre() == null || request.nombre().trim().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre del pack digital es obligatorio");
        }
        if (request.precioFijo() == null || request.precioFijo().compareTo(BigDecimal.ZERO) <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "El precio del pack digital debe ser mayor a cero");
        }
        if (request.costoFijo() != null && request.costoFijo().compareTo(BigDecimal.ZERO) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El costo del pack digital no puede ser negativo");
        }
    }

    private void aplicarCampos(Producto pack, PackDigitalAdminRequest request) {
        BigDecimal precio = request.precioFijo().setScale(2, RoundingMode.HALF_UP);
        BigDecimal costo = request.costoFijo() != null
                ? request.costoFijo().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        pack.setNombre(request.nombre().trim());
        pack.setDescripcion(request.descripcion() != null ? request.descripcion().trim() : null);
        pack.setTipo(TipoProducto.DIGITAL_PACK);
        pack.setCategoriaComercial(CategoriaProducto.DIGITAL);
        pack.setTecnicaDefault(TecnicaEstampado.NONE);
        pack.setInsumoBase(null);
        pack.setCategoria("Digital");
        pack.setDisenoListo(true);
        pack.setPersonalizable(false);
        pack.setBasico(false);
        pack.setRemera(false);
        pack.setTaza(false);
        if (pack.getEtiqueta() == null || pack.getEtiqueta().isBlank()) {
            pack.setEtiqueta("Pack PDF");
        }
        if (pack.getUnidad() == null || pack.getUnidad().isBlank()) {
            pack.setUnidad("pack");
        }
        pack.setPrecioFijo(precio);
        pack.setCostoFijo(costo);
        pack.setPrecio(precio.doubleValue());
    }

    private Producto buscarPackDigital(Integer id) {
        if (id == null) {
            throw error(HttpStatus.NOT_FOUND, "Pack digital no encontrado");
        }
        return productoRepository.findById(id)
                .filter(p -> p.getTipo() == TipoProducto.DIGITAL_PACK)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pack digital no encontrado"));
    }

    private boolean tieneArchivoAdjunto(Producto pack) {
        return pack.getArchivoDigitalKey() != null && !pack.getArchivoDigitalKey().isBlank();
    }

    private String extraerExtensionPermitida(String originalFilename) {
        if (originalFilename == null) {
            throw error(HttpStatus.BAD_REQUEST, "Solo se admiten packs en formato .pdf, .zip, .rar, .7z o .gz/.tar.gz");
        }
        String lower = originalFilename.trim().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".tar.gz")) {
            return ".tar.gz";
        }
        if (lower.endsWith(".tgz")) {
            return ".tgz";
        }
        if (lower.endsWith(".gz")) {
            return ".gz";
        }
        if (lower.endsWith(".7z")) {
            return ".7z";
        }
        if (lower.endsWith(".rar")) {
            return ".rar";
        }
        if (lower.endsWith(".zip")) {
            return ".zip";
        }
        if (lower.endsWith(".pdf")) {
            return ".pdf";
        }
        throw error(HttpStatus.BAD_REQUEST, "Solo se admiten packs en formato .pdf, .zip, .rar, .7z o .gz/.tar.gz");
    }

    private String detectarMimeStreamingPorMagicBytes(BufferedInputStream stream, String extension) throws IOException {
        stream.mark(HEADER_BUFFER_BYTES);
        byte[] header = new byte[8];
        int bytesRead = leerHastaCabecera(stream, header);
        stream.reset();

        if (".rar".equals(extension) && esRar(header, bytesRead)) {
            return "application/vnd.rar";
        }
        if (".zip".equals(extension) && esZip(header, bytesRead)) {
            return "application/zip";
        }
        if (".pdf".equals(extension) && esPdf(header, bytesRead)) {
            return "application/pdf";
        }
        if (".7z".equals(extension) && es7z(header, bytesRead)) {
            return "application/x-7z-compressed";
        }
        if ((".tar.gz".equals(extension) || ".tgz".equals(extension) || ".gz".equals(extension)) && esGzip(header, bytesRead)) {
            return "application/gzip";
        }
        throw error(HttpStatus.BAD_REQUEST, "El archivo del pack debe ser un PDF, ZIP, RAR, 7Z o GZ válido");
    }

    private int leerHastaCabecera(InputStream stream, byte[] buffer) throws IOException {
        int totalRead = 0;
        while (totalRead < buffer.length) {
            int read = stream.read(buffer, totalRead, buffer.length - totalRead);
            if (read == -1) {
                break;
            }
            totalRead += read;
        }
        return totalRead;
    }

    private boolean esRar(byte[] h, int len) {
        boolean rar4 = len >= 7
                && h[0] == 0x52 && h[1] == 0x61 && h[2] == 0x72 && h[3] == 0x21
                && h[4] == 0x1A && h[5] == 0x07 && h[6] == 0x00;
        boolean rar5 = len >= 8
                && h[0] == 0x52 && h[1] == 0x61 && h[2] == 0x72 && h[3] == 0x21
                && h[4] == 0x1A && h[5] == 0x07 && h[6] == 0x01 && h[7] == 0x00;
        return rar4 || rar5;
    }

    private boolean esZip(byte[] h, int len) {
        if (len < 4 || h[0] != 0x50 || h[1] != 0x4B) {
            return false;
        }
        return (h[2] == 0x03 && h[3] == 0x04)
                || (h[2] == 0x05 && h[3] == 0x06)
                || (h[2] == 0x07 && h[3] == 0x08);
    }

    private boolean esPdf(byte[] h, int len) {
        return len >= 4
                && h[0] == 0x25 && h[1] == 0x50 && h[2] == 0x44 && h[3] == 0x46;
    }

    private boolean es7z(byte[] h, int len) {
        return len >= 6
                && h[0] == 0x37 && h[1] == 0x7A && (h[2] & 0xFF) == 0xBC
                && (h[3] & 0xFF) == 0xAF && h[4] == 0x27 && h[5] == 0x1C;
    }

    private boolean esGzip(byte[] h, int len) {
        return len >= 2
                && h[0] == 0x1F && (h[1] & 0xFF) == 0x8B;
    }

    private String sanitizarNombreArchivo(String nombreOriginal, String extension) {
        String base = nombreOriginal == null ? "pack" : nombreOriginal.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        if (base.toLowerCase(Locale.ROOT).endsWith(extension)) {
            base = base.substring(0, base.length() - extension.length());
        } else {
            int punto = base.lastIndexOf('.');
            if (punto > 0) {
                base = base.substring(0, punto);
            }
        }
        base = base.replaceAll("[^A-Za-z0-9._-]", "_");
        base = base.substring(0, Math.min(base.length(), 100));
        return (base.isBlank() ? "pack" : base) + extension;
    }

    private void eliminarArchivoPrevioSilenciosamente(String previousKey, String newKey) {
        if (previousKey == null || !previousKey.startsWith(PRIVATE_PACKS_PREFIX) || previousKey.equals(newKey)) {
            return;
        }
        try {
            objectStorageService.deleteIfExists(previousKey);
        } catch (IOException ignored) {
            // La limpieza asíncrona/posterior no revierte la carga exitosa del nuevo archivo
        }
    }

    private PackDigitalAdminResponse toResponse(Producto p) {
        BigDecimal precio = p.getPrecioFijo() != null
                ? p.getPrecioFijo().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(p.getPrecio()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal costo = p.getCostoFijo() != null
                ? p.getCostoFijo().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new PackDigitalAdminResponse(
                p.getId(),
                p.getNombre(),
                p.getDescripcion(),
                precio,
                costo,
                p.getImagenPortadaUrl(),
                p.getArchivoDigitalKey(),
                p.getArchivoDigitalNombre(),
                p.getArchivoDigitalContentType(),
                p.getArchivoDigitalTamanoBytes(),
                tieneArchivoAdjunto(p),
                p.isPublicado(),
                p.isActivo()
        );
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
