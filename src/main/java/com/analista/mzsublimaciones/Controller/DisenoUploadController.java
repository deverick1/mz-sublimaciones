package com.analista.mzsublimaciones.Controller;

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

    @Autowired
    public DisenoUploadController(DisenoStorage storage, DisenoService disenoService) {
        this.storage = storage;
        this.disenoService = disenoService;
    }

    public DisenoUploadController(DisenoStorage storage) {
        this(storage, null);
    }

    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadDiseno(@RequestPart("file") MultipartFile file) {
        if (disenoService != null) {
            try {
                DisenoService.DisenoSubido subido = disenoService.subirDisenoPublico(file);
                return ResponseEntity.ok(Map.of(
                        "clave", subido.clave(),
                        "nombre", subido.nombreArchivo()
                ));
            } catch (ResponseStatusException e) {
                return ResponseEntity.status(e.getStatusCode())
                        .body(Map.of("error", e.getReason() != null ? e.getReason() : "Error al validar el archivo"));
            } catch (Exception e) {
                return ResponseEntity.status(500).body(Map.of("error", "No se pudo subir el archivo: " + e.getMessage()));
            }
        }

        try {
            String extension = "";
            if (file.getOriginalFilename() != null && file.getOriginalFilename().contains(".")) {
                extension = file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf("."));
            } else if (file.getContentType() != null) {
                switch (file.getContentType()) {
                    case "image/jpeg":
                        extension = ".jpg";
                        break;
                    case "image/png":
                        extension = ".png";
                        break;
                    case "application/pdf":
                        extension = ".pdf";
                        break;
                }
            }
            String clave = storage.guardar(file.getBytes(), extension);
            return ResponseEntity.ok(Map.of(
                    "clave", clave,
                    "nombre", file.getOriginalFilename() != null ? file.getOriginalFilename() : "diseno" + extension
            ));
        } catch (IOException e) {
            return ResponseEntity.status(500).body(Map.of("error", "No se pudo subir el archivo"));
        }
    }

    @GetMapping("/{clave}")
    public ResponseEntity<byte[]> obtenerDiseno(@PathVariable String clave) {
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
