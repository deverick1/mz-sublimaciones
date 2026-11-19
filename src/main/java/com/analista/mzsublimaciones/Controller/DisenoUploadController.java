package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Service.DisenoClienteService;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.DisenoStorage;
import org.springframework.beans.factory.annotation.Autowired;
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

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/publico/disenos")
public class DisenoUploadController {

    private final DisenoStorage storage;
    private final DisenoService disenoService;
    private final DisenoClienteService disenoClienteService;

    @Autowired
    public DisenoUploadController(
            DisenoStorage storage,
            DisenoService disenoService,
            DisenoClienteService disenoClienteService
    ) {
        this.storage = storage;
        this.disenoService = disenoService;
        this.disenoClienteService = disenoClienteService;
    }

    public DisenoUploadController(DisenoStorage storage, DisenoService disenoService) {
        this(storage, disenoService, null);
    }

    public DisenoUploadController(DisenoStorage storage) {
        this(storage, null, null);
    }

    public DisenoUploadController(DisenoClienteService disenoClienteService) {
        this(null, null, disenoClienteService);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadDiseno(
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "cara", required = false, defaultValue = "UNICA") String cara
    ) {
        if (disenoClienteService != null) {
            return ejecutarSubidaSegura(() -> {
                CaraDiseno caraEnum = disenoClienteService.parsearCara(cara);
                return ResponseEntity.ok(disenoClienteService.subirDiseno(file, caraEnum));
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
                () -> ResponseEntity.ok(disenoClienteService.subirDisenoDobleCara(frente, espalda)),
                "Error al validar los archivos",
                "No se pudieron subir los diseños"
        );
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
