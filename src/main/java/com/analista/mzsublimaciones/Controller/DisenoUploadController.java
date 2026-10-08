package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Service.DisenoStorage;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;
import java.io.IOException;

@RestController
@RequestMapping("/api/publico/disenos")
public class DisenoUploadController {

    private final DisenoStorage storage;

    public DisenoUploadController(DisenoStorage storage) {
        this.storage = storage;
    }

    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadDiseno(@RequestPart("file") MultipartFile file) {
        try {
            String extension = "";
            if (file.getOriginalFilename() != null && file.getOriginalFilename().contains(".")) {
                extension = file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf("."));
            } else if (file.getContentType() != null) {
                switch(file.getContentType()) {
                    case "image/jpeg": extension = ".jpg"; break;
                    case "image/png": extension = ".png"; break;
                }
            }
            String clave = storage.guardar(file.getBytes(), extension);
            return ResponseEntity.ok(Map.of("clave", clave, "nombre", file.getOriginalFilename() != null ? file.getOriginalFilename() : "diseno.jpg"));
        } catch (IOException e) {
            return ResponseEntity.status(500).body(Map.of("error", "No se pudo subir el archivo"));
        }
    }
}
