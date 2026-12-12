package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.StoredObject;
import com.analista.mzsublimaciones.service.ObjectStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.nio.file.NoSuchFileException;

@RestController
@RequestMapping("/storage/public")
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class PublicStorageController {

    private static final String ROUTE_PREFIX = "/storage/public/";

    private final ObjectStorageService storageService;

    public PublicStorageController(ObjectStorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/**")
    public ResponseEntity<StreamingResponseBody> servePublicObject(HttpServletRequest request) {
        String path = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);
        if (path == null || !path.startsWith(ROUTE_PREFIX)) {
            return ResponseEntity.badRequest().build();
        }
        String key = "public/" + path.substring(ROUTE_PREFIX.length());

        try {
            StoredObject stored = storageService.openStream(key);
            MediaType mediaType = MediaType.parseMediaType(stored.contentType());
            StreamingResponseBody body = outputStream -> {
                try (stored) {
                    stored.inputStream().transferTo(outputStream);
                }
            };
            ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400");
            if (stored.sizeBytes() >= 0) {
                builder.contentLength(stored.sizeBytes());
            }
            return builder.body(body);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        } catch (NoSuchFileException ex) {
            return ResponseEntity.notFound().build();
        } catch (IOException ex) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
