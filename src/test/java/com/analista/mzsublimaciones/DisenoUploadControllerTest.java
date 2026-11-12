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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link DisenoUploadController} following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-03 of [WEB-03].
 */
class DisenoUploadControllerTest {

    private DisenoStorage storage;
    private DisenoUploadController controller;

    @BeforeEach
    void setUp() {
        storage = mock(DisenoStorage.class);
        controller = new DisenoUploadController(storage);
    }

    @Test
    @DisplayName("CA-03: Obtener diseño por clave devuelve los bytes y Content-Type PNG cuando existe")
    void shouldReturnOkWithBytesAndPngContentType_whenDesignExists() throws IOException {
        // ARRANGE
        byte[] contenido = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        when(storage.leer("abc-123.png")).thenReturn(contenido);

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno("abc-123.png");

        // ASSERT
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.IMAGE_PNG, response.getHeaders().getContentType());
        assertArrayEquals(contenido, response.getBody());
        verify(storage).leer("abc-123.png");
    }

    @Test
    @DisplayName("CA-03: Obtener diseño devuelve 404 Not Found cuando el archivo no existe")
    void shouldReturnNotFound_whenDesignFileDoesNotExist() throws IOException {
        // ARRANGE
        when(storage.leer("inexistente.jpg")).thenThrow(new NoSuchFileException("inexistente.jpg"));

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno("inexistente.jpg");

        // ASSERT
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        verify(storage).leer("inexistente.jpg");
    }

    @Test
    @DisplayName("CA-03: Obtener diseño devuelve 400 Bad Request cuando la clave de almacenamiento es inválida")
    void shouldReturnBadRequest_whenStorageKeyIsInvalid() throws IOException {
        // ARRANGE
        when(storage.leer("../hack.png")).thenThrow(new IllegalArgumentException("Clave inválida"));

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno("../hack.png");

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(storage).leer("../hack.png");
    }
}
