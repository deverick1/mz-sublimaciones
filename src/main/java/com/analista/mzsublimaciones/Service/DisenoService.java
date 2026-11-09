package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Repository.PedidoItemDisenoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

@Service
public class DisenoService {

    private static final Logger logger = LoggerFactory.getLogger(DisenoService.class);
    public static final int MAX_ARCHIVOS = 20;
    public static final long MAX_BYTES_POR_ARCHIVO = 5L * 1024 * 1024;
    public static final long MAX_BYTES_TOTALES = 20L * 1024 * 1024;
    private static final long MAX_PIXELES = 50_000_000L;

    private final PedidoItemDisenoRepository disenoRepository;
    private final PedidoRepository pedidoRepository;
    private final DisenoStorage storage;

    public DisenoService(
            PedidoItemDisenoRepository disenoRepository,
            PedidoRepository pedidoRepository,
            DisenoStorage storage
    ) {
        this.disenoRepository = disenoRepository;
        this.pedidoRepository = pedidoRepository;
        this.storage = storage;
    }

    public List<ArchivoValidado> validarArchivos(List<MultipartFile> archivos) {
        if (archivos == null || archivos.isEmpty()) {
            return List.of();
        }
        if (archivos.size() > MAX_ARCHIVOS) {
            throw error(HttpStatus.BAD_REQUEST, "Se permiten hasta 20 diseños por pedido.");
        }
        long total = archivos.stream().mapToLong(MultipartFile::getSize).sum();
        if (total > MAX_BYTES_TOTALES) {
            throw error(HttpStatus.BAD_REQUEST, "Los diseños adjuntos no pueden superar 20 MB en total.");
        }

        return archivos.stream().map(this::validarArchivo).toList();
    }

    @Transactional
    public PedidoItemDiseno guardarDiseno(
            PedidoItemDiseno diseno,
            ArchivoValidado archivo
    ) {
        String clave = null;
        try {
            if (archivo != null) {
                clave = storage.guardar(archivo.contenido(), archivo.extension());
                diseno.setClaveAlmacenamiento(clave);
                diseno.setDisponible(true);
            }
            PedidoItemDiseno guardado = disenoRepository.saveAndFlush(diseno);
            registrarLimpiezaSiHayRollback(clave);
            return guardado;
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo almacenar el diseño adjunto.", exception);
        } catch (RuntimeException exception) {
            if (clave != null) {
                try {
                    storage.eliminar(clave);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw exception;
        }
    }

    private void registrarLimpiezaSiHayRollback(String clave) {
        if (clave == null || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    storage.eliminar(clave);
                } catch (IOException exception) {
                    logger.error("No se pudo limpiar el diseño {} después de revertir el pedido.", clave, exception);
                }
            }
        });
    }

    public void eliminarAlmacenamiento(String clave) {
        try {
            storage.eliminar(clave);
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo limpiar un archivo de diseño temporal.", exception);
        }
    }

    @Transactional(readOnly = true)
    public ArchivoAlmacenado leerDiseno(int pedidoId, int itemId, int disenoId) {
        PedidoItemDiseno diseno = disenoRepository.findById(disenoId)
                .filter(itemDiseno -> itemDiseno.getPedidoItem().getId() == itemId
                        && itemDiseno.getPedidoItem().getPedido().getId() == pedidoId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "No se encontró el diseño solicitado."));
        if (diseno.getClaveAlmacenamiento() == null) {
            throw error(HttpStatus.GONE, "Este diseño ya venció y fue eliminado.");
        }
        try {
            return new ArchivoAlmacenado(
                    storage.leer(diseno.getClaveAlmacenamiento()),
                    diseno.getTipoContenido(),
                    diseno.getNombreArchivo()
            );
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo leer el diseño almacenado.", exception);
        }
    }

    @Transactional
    public int eliminarDisenosVencidos(LocalDateTime ahora) {
        List<PedidoItemDiseno> vencidos =
                disenoRepository.findByFechaExpiracionLessThanEqualAndClaveAlmacenamientoIsNotNull(ahora);
        for (PedidoItemDiseno diseno : vencidos) {
            try {
                storage.eliminar(diseno.getClaveAlmacenamiento());
                diseno.setClaveAlmacenamiento(null);
                diseno.setDisponible(false);
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "No se pudo eliminar el diseño vencido " + diseno.getId() + ".", exception);
            }
        }
        var fotosAnteriores = pedidoRepository.findByFechaInicioProduccionBeforeWithLegacyDesign(
                ahora.minusDays(7));
        fotosAnteriores.forEach(pedido -> {
            pedido.setFotoDiseno(null);
            pedidoRepository.save(pedido);
        });
        return vencidos.size() + fotosAnteriores.size();
    }

    @Transactional
    public void eliminarDisenosDelPedido(int pedidoId) {
        List<PedidoItemDiseno> disenos = disenoRepository.findByPedidoId(pedidoId);
        for (PedidoItemDiseno diseno : disenos) {
            if (diseno.getClaveAlmacenamiento() != null) {
                eliminarAlmacenamiento(diseno.getClaveAlmacenamiento());
                diseno.setClaveAlmacenamiento(null);
                diseno.setDisponible(false);
                disenoRepository.save(diseno);
            }
        }
    }

    public record DisenoSubido(String clave, String nombreArchivo, String tipoContenido) {}

    public DisenoSubido subirDisenoPublico(MultipartFile file) {
        ArchivoValidado validado = validarArchivo(file);
        try {
            String clave = storage.guardar(validado.contenido(), validado.extension());
            return new DisenoSubido(clave, validado.nombreArchivo(), validado.tipoContenido());
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo almacenar el archivo de diseño.", e);
        }
    }

    private ArchivoValidado validarArchivo(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "Uno de los diseños adjuntos está vacío.");
        }
        if (archivo.getSize() > MAX_BYTES_POR_ARCHIVO) {
            throw error(HttpStatus.BAD_REQUEST, "Cada diseño debe pesar como máximo 5 MB.");
        }

        try {
            byte[] bytes = archivo.getBytes();
            String extension;
            String contentType;
            if (esPng(bytes)) {
                extension = ".png";
                contentType = "image/png";
                validarDimensiones(bytes);
            } else if (esJpeg(bytes)) {
                extension = ".jpg";
                contentType = "image/jpeg";
                validarDimensiones(bytes);
            } else if (esPdf(bytes)) {
                extension = ".pdf";
                contentType = "application/pdf";
            } else {
                throw error(HttpStatus.BAD_REQUEST, "Los diseños deben ser archivos PNG, JPEG o PDF válidos.");
            }
            String nombre = archivo.getOriginalFilename() == null
                    ? "diseno" + extension
                    : PathUtil.nombreSeguro(archivo.getOriginalFilename(), extension);
            return new ArchivoValidado(bytes, extension, contentType, nombre);
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo validar uno de los diseños adjuntos.", exception);
        }
    }

    private void validarDimensiones(byte[] bytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw error(HttpStatus.BAD_REQUEST, "No se pudo leer una de las imágenes.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw error(HttpStatus.BAD_REQUEST, "El archivo adjunto no es una imagen válida.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_PIXELES) {
                    throw error(HttpStatus.BAD_REQUEST,
                            "La imagen supera la resolución máxima permitida.");
                }
            } finally {
                reader.dispose();
            }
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
        return bytes != null && bytes.length >= 4
                && bytes[0] == 0x25 // %
                && bytes[1] == 0x50 // P
                && bytes[2] == 0x44 // D
                && bytes[3] == 0x46; // F
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    public record ArchivoValidado(byte[] contenido, String extension, String tipoContenido, String nombreArchivo) {
    }

    public record ArchivoAlmacenado(byte[] contenido, String tipoContenido, String nombreArchivo) {
    }

    private static class PathUtil {
        private static String nombreSeguro(String nombreOriginal, String extension) {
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
    }
}
