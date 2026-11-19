package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Storage.LocalObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageProperties;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test suite for {@link LocalObjectStorageService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-06 and CA-07 of [M01].
 */
class LocalObjectStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalObjectStorageService storageService;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties(
                "local",
                tempDir.toString(),
                "/storage",
                null
        );
        storageService = new LocalObjectStorageService(properties);
    }

    @Test
    @DisplayName("CA-06: Subida pública genera clave public/, URL pública y permite streaming exacto")
    void shouldUploadPublicObjectAndExposePublicUrl_whenVisibilityIsPublic() throws IOException {
        // ARRANGE
        byte[] content = "contenido-imagen-png".getBytes(StandardCharsets.UTF_8);

        // ACT
        ObjectUploadResult result = storageService.upload(
                StorageVisibility.PUBLIC,
                "productos",
                "remera.png",
                "image/png",
                new ByteArrayInputStream(content),
                content.length
        );

        // ASSERT
        assertTrue(result.key().startsWith("public/productos/"));
        assertTrue(result.key().endsWith(".png"));
        assertEquals("/storage/" + result.key(), result.publicUrl());
        assertEquals(Optional.of("/storage/" + result.key()), storageService.resolvePublicUrl(result.key()));

        try (StoredObject stored = storageService.openStream(result.key())) {
            assertEquals(result.key(), stored.key());
            assertArrayEquals(content, stored.inputStream().readAllBytes());
        }
    }

    @Test
    @DisplayName("CA-06 / CA-07 / RN-04: Subida privada oculta URL pública y borra idempotente")
    void shouldUploadPrivateObjectHidePublicUrlAndDeleteIdempotently_whenVisibilityIsPrivate() throws IOException {
        // ARRANGE
        byte[] content = "rar-pack-bytes".getBytes(StandardCharsets.UTF_8);

        // ACT
        ObjectUploadResult result = storageService.upload(
                StorageVisibility.PRIVATE,
                "packs-digitales",
                "pack.rar",
                "application/vnd.rar",
                new ByteArrayInputStream(content),
                content.length
        );

        // ASSERT
        assertTrue(result.key().startsWith("private/packs-digitales/"));
        assertTrue(result.key().endsWith(".rar"));
        assertNull(result.publicUrl());
        assertTrue(storageService.resolvePublicUrl(result.key()).isEmpty());

        try (StoredObject stored = storageService.openStream(result.key())) {
            assertArrayEquals(content, stored.inputStream().readAllBytes());
        }

        storageService.deleteIfExists(result.key());
        assertDoesNotThrow(() -> storageService.deleteIfExists(result.key()));
    }

    @ParameterizedTest(name = "CA-07: Rechaza clave insegura {0}")
    @ValueSource(strings = {
            "../secreto.txt",
            "private/../../etc/passwd",
            "/etc/passwd",
            "public\\..\\private\\x.png",
            "carpeta-sin-visibilidad/a.png"
    })
    @DisplayName("CA-07: Previene Path Traversal y claves fuera de public/ o private/")
    void shouldThrowIllegalArgumentException_whenStorageKeyIsUnsafe(String unsafeKey) {
        // ARRANGE (unsafeKey provided by ValueSource)

        // ACT & ASSERT
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                storageService.openStream(unsafeKey));

        assertNotNull(ex.getMessage());
        assertTrue(ex.getMessage().toLowerCase().contains("inválida"));
    }
}
