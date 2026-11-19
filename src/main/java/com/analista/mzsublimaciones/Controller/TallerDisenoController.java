package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Service.DisenoClienteService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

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
            @RequestParam("storageKey") String storageKey
    ) {
        StoredObject stored = disenoClienteService.abrirStreamPrivado(storageKey);
        MediaType mediaType = stored.contentType() != null
                ? MediaType.parseMediaType(stored.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;

        StreamingResponseBody body = outputStream -> {
            try (StoredObject resource = stored) {
                resource.inputStream().transferTo(outputStream);
            }
        };

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(mediaType)
                .body(body);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "Error al acceder al diseño"));
    }
}
