package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.DisenoClienteUploadResponse;
import com.analista.mzsublimaciones.model.CaraDiseno;
import com.analista.mzsublimaciones.service.DisenoClienteService;
import com.analista.mzsublimaciones.service.DisenoService;
import com.analista.mzsublimaciones.service.DisenoStorage;
import com.analista.mzsublimaciones.service.JwtService;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/publico/disenos")
public class DisenoUploadController {

    private final DisenoStorage storage;
    private final DisenoService disenoService;
    private final DisenoClienteService disenoClienteService;
    private final JwtService jwtService;

    @Autowired
    public DisenoUploadController(
            DisenoStorage storage,
            DisenoService disenoService,
            DisenoClienteService disenoClienteService,
            JwtService jwtService
    ) {
        this.storage = storage;
        this.disenoService = disenoService;
        this.disenoClienteService = disenoClienteService;
        this.jwtService = jwtService;
    }

    public DisenoUploadController(
            DisenoStorage storage,
            DisenoService disenoService,
            DisenoClienteService disenoClienteService
    ) {
        this(storage, disenoService, disenoClienteService, null);
    }

    public DisenoUploadController(DisenoStorage storage, DisenoService disenoService) {
        this(storage, disenoService, null, null);
    }

    public DisenoUploadController(DisenoStorage storage) {
        this(storage, null, null, null);
    }

    public DisenoUploadController(DisenoClienteService disenoClienteService) {
        this(null, null, disenoClienteService, null);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadDiseno(
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "cara", required = false, defaultValue = "UNICA") String cara
    ) {
        if (disenoClienteService != null) {
            return ejecutarSubidaSegura(() -> {
                CaraDiseno caraEnum = disenoClienteService.parsearCara(cara);
                DisenoClienteUploadResponse uploaded = disenoClienteService.subirDiseno(file, caraEnum);
                return ResponseEntity.ok(enriquecerRespuestaUpload(uploaded, esPreviewMockup(file)));
            }, "Error al validar el archivo", "No se pudo subir el archivo");
        }

        if (disenoService != null) {
            return ejecutarSubidaSegura(() -> {
                DisenoService.DisenoSubido subido = disenoService.subirDisenoPublico(file);
                return ResponseEntity.ok(Map.of(
                        "clave", subido.clave(),
                        "nombre", subido.nombreArchivo()
                ));
            }, "Error al validar el archivo", "No se pudo subir el archivo");
        }

        try {
            String extension = extraerExtensionSegura(file);
            String clave = storage.guardar(file.getBytes(), extension);
            return ResponseEntity.ok(Map.of(
                    "clave", clave,
                    "nombre", file.getOriginalFilename() != null ? file.getOriginalFilename() : "diseno" + extension
            ));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "No se pudo subir el archivo"));
        }
    }

    @PostMapping("/upload-doble-cara")
    public ResponseEntity<?> uploadDobleCara(
            @RequestPart(value = "frente", required = false) MultipartFile frente,
            @RequestPart(value = "espalda", required = false) MultipartFile espalda
    ) {
        if (disenoClienteService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "El servicio de almacenamiento privado no está disponible"));
        }
        return ejecutarSubidaSegura(
                () -> {
                    var doble = disenoClienteService.subirDisenoDobleCara(frente, espalda);
                    if (jwtService == null) {
                        return ResponseEntity.ok(doble);
                    }
                    Map<String, Object> response = new LinkedHashMap<>();
                    response.put("frente", enriquecerRespuestaUpload(doble.frente(), false));
                    response.put("espalda", enriquecerRespuestaUpload(doble.espalda(), false));
                    return ResponseEntity.ok(response);
                },
                "Error al validar los archivos",
                "No se pudieron subir los diseños"
        );
    }

    @GetMapping("/preview")
    public ResponseEntity<StreamingResponseBody> obtenerPreviewPrivado(
            @RequestParam("storageKey") String storageKey,
            @RequestParam("token") String token
    ) {
        if (jwtService == null || disenoClienteService == null
                || !jwtService.esTokenPreviewValido(token, storageKey)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        StoredObject stored = disenoClienteService.abrirStreamPrivado(storageKey);
        MediaType mediaType = stored.contentType() != null
                ? MediaType.parseMediaType(stored.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        if (!MediaType.IMAGE_JPEG.isCompatibleWith(mediaType)
                && !MediaType.IMAGE_PNG.isCompatibleWith(mediaType)) {
            try {
                stored.close();
            } catch (IOException exception) {
                throw new IllegalStateException("No se pudo cerrar el archivo de preview", exception);
            }
            return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).build();
        }

        StreamingResponseBody body = outputStream -> {
            try (StoredObject resource = stored) {
                resource.inputStream().transferTo(outputStream);
            }
        };
        ResponseEntity.BodyBuilder response = ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .contentType(mediaType);
        if (stored.sizeBytes() > 0) {
            response.contentLength(stored.sizeBytes());
        }
        return response.body(body);
    }

    private Object enriquecerRespuestaUpload(DisenoClienteUploadResponse uploaded, boolean esMockup) {
        if (uploaded == null || jwtService == null || !esImagenEditableOPreview(uploaded.contentType())) {
            return uploaded;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("storageKey", uploaded.storageKey());
        response.put("clave", uploaded.clave());
        response.put("cara", uploaded.cara());
        response.put("nombreOriginal", uploaded.nombreOriginal());
        response.put("nombre", uploaded.nombre());
        response.put("contentType", uploaded.contentType());
        response.put("tamanoBytes", uploaded.tamanoBytes());
        String signedUrl = construirPreviewUrl(uploaded.storageKey());
        if (esMockup) {
            response.put("previewUrl", signedUrl);
        } else {
            response.put("disenoUrl", signedUrl);
        }
        return response;
    }

    private boolean esImagenEditableOPreview(String contentType) {
        if (contentType == null) {
            return false;
        }
        String normalized = contentType.trim().toLowerCase(Locale.ROOT);
        return MediaType.IMAGE_PNG_VALUE.equals(normalized)
                || MediaType.IMAGE_JPEG_VALUE.equals(normalized);
    }

    private boolean esPreviewMockup(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) {
            return false;
        }
        String normalized = originalFilename.replace('\\', '/');
        String basename = normalized.substring(normalized.lastIndexOf('/') + 1);
        return basename.toLowerCase(Locale.ROOT).startsWith("mockup-");
    }

    private String construirPreviewUrl(String storageKey) {
        String token = jwtService.generarTokenPreview(storageKey);
        return "/api/publico/disenos/preview?storageKey="
                + UriUtils.encodeQueryParam(storageKey, StandardCharsets.UTF_8)
                + "&token=" + UriUtils.encodeQueryParam(token, StandardCharsets.UTF_8);
    }

    private ResponseEntity<?> ejecutarSubidaSegura(
            java.util.function.Supplier<ResponseEntity<?>> action,
            String validationFallback,
            String serverErrorPrefix
    ) {
        try {
            return action.get();
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode())
                    .body(Map.of("error", e.getReason() != null ? e.getReason() : validationFallback));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", serverErrorPrefix + ": " + e.getMessage()));
        }
    }

    private String extraerExtensionSegura(MultipartFile file) {
        if (file.getOriginalFilename() != null && file.getOriginalFilename().contains(".")) {
            return file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf("."));
        }
        if (file.getContentType() != null) {
            switch (file.getContentType()) {
                case "image/jpeg":
                    return ".jpg";
                case "image/png":
                    return ".png";
                case "application/pdf":
                    return ".pdf";
                default:
                    return "";
            }
        }
        return "";
    }

    @GetMapping("/{clave}")
    public ResponseEntity<byte[]> obtenerDiseno(@PathVariable String clave) {
        if (clave != null && clave.trim().toLowerCase(Locale.ROOT).startsWith("private/")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (storage == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        try {
            byte[] contenido = storage.leer(clave);
            MediaType mediaType = resolverMediaType(clave);
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .body(contenido);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    private MediaType resolverMediaType(String clave) {
        if (clave != null) {
            String lower = clave.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
            if (lower.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        }
        return MediaType.IMAGE_JPEG;
    }
}
