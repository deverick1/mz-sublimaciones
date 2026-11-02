package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.DisenoUploadController;
import com.analista.mzsublimaciones.Service.DisenoStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.nio.file.NoSuchFileException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DisenoUploadControllerTest {

    private DisenoStorage storage;
    private DisenoUploadController controller;

    @BeforeEach
    void setUp() {
        storage = mock(DisenoStorage.class);
        controller = new DisenoUploadController(storage);
    }

    @Test
    @DisplayName("Obtener diseño por clave devuelve los bytes y Content-Type PNG para poder reeditarlo en el editor")
    void obtenerDisenoDevuelveBytesYContentTypeCorrectoCuandoExiste() throws IOException {
        byte[] contenido = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        when(storage.leer("abc-123.png")).thenReturn(contenido);

        ResponseEntity<byte[]> response = controller.obtenerDiseno("abc-123.png");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.IMAGE_PNG, response.getHeaders().getContentType());
        assertArrayEquals(contenido, response.getBody());
    }

    @Test
    @DisplayName("Obtener diseño devuelve 404 cuando el archivo no existe en el almacenamiento")
    void obtenerDisenoDevuelve404CuandoNoExiste() throws IOException {
        when(storage.leer("inexistente.jpg")).thenThrow(new NoSuchFileException("inexistente.jpg"));

        ResponseEntity<byte[]> response = controller.obtenerDiseno("inexistente.jpg");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    @DisplayName("Obtener diseño devuelve 400 cuando la clave es inválida")
    void obtenerDisenoDevuelve400CuandoClaveEsInvalida() throws IOException {
        when(storage.leer("../hack.png")).thenThrow(new IllegalArgumentException("Clave inválida"));

        ResponseEntity<byte[]> response = controller.obtenerDiseno("../hack.png");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
}

