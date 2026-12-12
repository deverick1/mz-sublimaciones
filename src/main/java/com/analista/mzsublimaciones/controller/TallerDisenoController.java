package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.service.DisenoClienteService;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/pedidos/disenos")
public class TallerDisenoController {

    private final DisenoClienteService disenoClienteService;

    public TallerDisenoController(DisenoClienteService disenoClienteService) {
        this.disenoClienteService = disenoClienteService;
    }

    @GetMapping("/privado")
    public ResponseEntity<StreamingResponseBody> descargarDisenoPrivado(
            @RequestParam("storageKey") String storageKey,
            @RequestParam(name = "download", defaultValue = "false") boolean download,
            @RequestParam(name = "filename", required = false) String filename
    ) {
        StoredObject stored = disenoClienteService.abrirStreamPrivado(storageKey);
        MediaType mediaType = stored.contentType() != null
                ? MediaType.parseMediaType(stored.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        String safeFilename = resolverNombreSeguro(filename, storageKey, mediaType);
        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(safeFilename, StandardCharsets.UTF_8)
                .build();

        StreamingResponseBody body = outputStream -> {
            try (StoredObject resource = stored) {
                resource.inputStream().transferTo(outputStream);
            }
        };

        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(mediaType);
        if (stored.sizeBytes() > 0) {
            builder.contentLength(stored.sizeBytes());
        }
        return builder.body(body);
    }

    private String resolverNombreSeguro(String rawFilename, String storageKey, MediaType mediaType) {
        String candidate = rawFilename;
        if (candidate == null || candidate.isBlank()) {
            if (storageKey != null) {
                String normalizedKey = storageKey.replace('\\', '/');
                int slash = normalizedKey.lastIndexOf('/');
                candidate = slash >= 0 ? normalizedKey.substring(slash + 1) : normalizedKey;
            }
        }
        if (candidate != null) {
            String normalized = candidate.replace('\\', '/');
            int slash = normalized.lastIndexOf('/');
            if (slash >= 0) {
                normalized = normalized.substring(slash + 1);
            }
            normalized = normalized
                    .replaceAll("[\\r\\n\\u0000]", "")
                    .replaceAll("[^A-Za-z0-9._ -]", "_");
            while (normalized.contains("..")) {
                normalized = normalized.replace("..", "_");
            }
            normalized = normalized.replaceAll("^[.\\s]+|[.\\s]+$", "");
            if (normalized.length() > 120) {
                normalized = normalized.substring(0, 120);
            }
            if (!normalized.isBlank()) {
                return normalized;
            }
        }
        return "diseno" + extensionDesdeMediaType(mediaType);
    }

    private String extensionDesdeMediaType(MediaType mediaType) {
        if (MediaType.IMAGE_PNG.isCompatibleWith(mediaType)) {
            return ".png";
        }
        if (MediaType.IMAGE_JPEG.isCompatibleWith(mediaType)) {
            return ".jpg";
        }
        if (MediaType.APPLICATION_PDF.isCompatibleWith(mediaType)) {
            return ".pdf";
        }
        return "";
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "Error al acceder al diseño"));
    }
}
