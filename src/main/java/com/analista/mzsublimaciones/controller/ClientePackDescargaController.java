package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.ClienteDescargaDto;
import com.analista.mzsublimaciones.service.PackDigitalDescargaService;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
public class ClientePackDescargaController {

    private final PackDigitalDescargaService descargaService;

    public ClientePackDescargaController(PackDigitalDescargaService descargaService) {
        this.descargaService = descargaService;
    }

    @GetMapping("/api/cliente/descargas")
    public List<ClienteDescargaDto> listarMisDescargas(Authentication authentication) {
        String email = extraerEmailAutenticado(authentication);
        return descargaService.listarDescargasCliente(email);
    }

    @GetMapping("/cliente/packs/descargar/{detalleId}")
    public ResponseEntity<StreamingResponseBody> descargarPackDigital(
            @PathVariable Integer detalleId,
            Authentication authentication
    ) {
        String email = extraerEmailAutenticado(authentication);
        PackDigitalDescargaService.DescargaPackPreparada preparada =
                descargaService.prepararDescargaSegura(detalleId, email);

        MediaType mediaType = MediaType.parseMediaType(preparada.contentType());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(preparada.nombreArchivo(), StandardCharsets.UTF_8)
                .build();

        StreamingResponseBody body = outputStream -> {
            try (StoredObject stored = preparada.storedObject()) {
                stored.inputStream().transferTo(outputStream);
            }
        };

        ResponseEntity.BodyBuilder responseBuilder = ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(mediaType);

        if (preparada.tamanoBytes() > 0) {
            responseBuilder.contentLength(preparada.tamanoBytes());
        }

        return responseBuilder.body(body);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() != null
                        ? exception.getReason()
                        : "No se pudo procesar la descarga"));
    }

    private String extraerEmailAutenticado(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        return authentication.getName();
    }
}
