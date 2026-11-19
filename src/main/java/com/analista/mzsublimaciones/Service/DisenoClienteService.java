package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.DisenoClienteUploadResponse;
import com.analista.mzsublimaciones.Dto.DisenoDobleCaraResponse;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.Iterator;
import java.util.Locale;

/**
 * Gestión v3 de archivos de diseño personalizados para clientes sobre {@link ObjectStorageService}
 * con visibilidad {@link StorageVisibility#PRIVATE} y soporte de doble cara ({@code FRENTE}/{@code ESPALDA}).
 */
@Service
public class DisenoClienteService {

    public static final long MAX_BYTES_DISENO = 10L * 1024 * 1024;
    private static final long MAX_PIXELES = 50_000_000L;
    private static final String FOLDER_DISENOS_CLIENTES = "disenos-clientes";
    private static final String PRIVATE_DISENOS_PREFIX = "private/disenos-clientes/";

    private final ObjectStorageService objectStorageService;

    public DisenoClienteService(ObjectStorageService objectStorageService) {
        this.objectStorageService = objectStorageService;
    }

    public CaraDiseno parsearCara(String rawCara) {
        if (rawCara == null || rawCara.isBlank()) {
            return CaraDiseno.UNICA;
        }
        try {
            return CaraDiseno.valueOf(rawCara.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw error(HttpStatus.BAD_REQUEST, "La cara del diseño debe ser UNICA, FRENTE o ESPALDA");
        }
    }

    public DisenoClienteUploadResponse subirDiseno(MultipartFile file, CaraDiseno cara) {
        CaraDiseno caraEfectiva = cara != null ? cara : CaraDiseno.UNICA;
        ArchivoValidado validado = validarArchivo(file);

        ObjectUploadResult uploadResult;
        try {
            uploadResult = objectStorageService.upload(
                    StorageVisibility.PRIVATE,
                    FOLDER_DISENOS_CLIENTES,
                    validado.nombreOriginal(),
                    validado.contentType(),
                    new ByteArrayInputStream(validado.contenido()),
                    validado.contenido().length
            );
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo almacenar el diseño del cliente en Object Storage", ex);
        }

        return new DisenoClienteUploadResponse(
                uploadResult.key(),
                uploadResult.key(),
                caraEfectiva,
                validado.nombreOriginal(),
                validado.nombreOriginal(),
                validado.contentType(),
                uploadResult.sizeBytes()
        );
    }

    public DisenoDobleCaraResponse subirDisenoDobleCara(MultipartFile frente, MultipartFile espalda) {
        if (frente == null || frente.isEmpty() || espalda == null || espalda.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Para la estampa Frente + espalda debés adjuntar ambos archivos (FRENTE y ESPALDA)");
        }

        DisenoClienteUploadResponse frenteSubido = subirDiseno(frente, CaraDiseno.FRENTE);
        try {
            DisenoClienteUploadResponse espaldaSubido = subirDiseno(espalda, CaraDiseno.ESPALDA);
            return new DisenoDobleCaraResponse(frenteSubido, espaldaSubido);
        } catch (RuntimeException ex) {
            limpiarSilenciosamente(frenteSubido.storageKey());
            throw ex;
        }
    }

    public StoredObject abrirStreamPrivado(String storageKey) {
        validarClavePrivadaDiseno(storageKey);
        try {
            return objectStorageService.openStream(storageKey.trim());
        } catch (NoSuchFileException ex) {
            throw error(HttpStatus.NOT_FOUND, "Diseño privado no encontrado");
        } catch (IllegalArgumentException ex) {
            throw error(HttpStatus.BAD_REQUEST, "Clave de diseño privado inválida");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer el diseño privado desde Object Storage", ex);
        }
    }

    private void validarClavePrivadaDiseno(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "Clave de diseño privado inválida");
        }
        String clean = storageKey.trim();
        if (!clean.startsWith(PRIVATE_DISENOS_PREFIX)
                || clean.length() <= PRIVATE_DISENOS_PREFIX.length()
                || clean.contains("..")
                || clean.contains("\\")) {
            throw error(HttpStatus.BAD_REQUEST, "Clave de diseño privado inválida");
        }
    }

    private ArchivoValidado validarArchivo(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El archivo de diseño es obligatorio");
        }
        if (file.getSize() > MAX_BYTES_DISENO) {
            throw error(HttpStatus.BAD_REQUEST, "Cada diseño debe pesar como máximo 10 MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer el archivo de diseño adjunto", ex);
        }

        FormatoDetectado formato = detectarFormatoPorMagicBytes(bytes);
        if (formato.esImagen()) {
            validarDimensionesImagen(bytes);
        }

        String nombreSanitizado = sanitizarNombreArchivo(file.getOriginalFilename(), formato.extension());
        return new ArchivoValidado(bytes, formato.contentType(), nombreSanitizado);
    }

    private FormatoDetectado detectarFormatoPorMagicBytes(byte[] bytes) {
        if (esPng(bytes)) {
            return new FormatoDetectado(".png", "image/png", true);
        }
        if (esJpeg(bytes)) {
            return new FormatoDetectado(".jpg", "image/jpeg", true);
        }
        if (esPdf(bytes)) {
            return new FormatoDetectado(".pdf", "application/pdf", false);
        }
        throw error(HttpStatus.BAD_REQUEST, "Los diseños deben ser archivos PNG, JPEG o PDF válidos");
    }

    private void validarDimensionesImagen(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw error(HttpStatus.BAD_REQUEST, "No se pudo leer la imagen adjunta");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw error(HttpStatus.BAD_REQUEST, "El archivo adjunto no es una imagen válida");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_PIXELES) {
                    throw error(HttpStatus.BAD_REQUEST, "La imagen supera la resolución máxima permitida");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudieron validar las dimensiones de la imagen", ex);
        }
    }

    private boolean esPng(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xff) == 0x89
                && bytes[1] == 0x50 && bytes[2] == 0x4e && bytes[3] == 0x47
                && bytes[4] == 0x0d && bytes[5] == 0x0a && bytes[6] == 0x1a && bytes[7] == 0x0a;
    }

    private boolean esJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff;
    }

    private boolean esPdf(byte[] bytes) {
        return bytes.length >= 4
                && bytes[0] == 0x25
                && bytes[1] == 0x50
                && bytes[2] == 0x44
                && bytes[3] == 0x46;
    }

    private String sanitizarNombreArchivo(String nombreOriginal, String extension) {
        if (nombreOriginal == null || nombreOriginal.isBlank()) {
            return "diseno" + extension;
        }
        String base = nombreOriginal.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        base = base.replaceAll("[^A-Za-z0-9._-]", "_");
        int punto = base.lastIndexOf('.');
        if (punto > 0) {
            base = base.substring(0, punto);
        }
        base = base.substring(0, Math.min(base.length(), 100));
        return (base.isBlank() ? "diseno" : base) + extension.toLowerCase(Locale.ROOT);
    }

    private void limpiarSilenciosamente(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            objectStorageService.deleteIfExists(storageKey);
        } catch (IOException ignored) {
            // La falla en limpieza posterior no oculta el error original de validación
        }
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record ArchivoValidado(byte[] contenido, String contentType, String nombreOriginal) {
    }

    private record FormatoDetectado(String extension, String contentType, boolean esImagen) {
    }
}
