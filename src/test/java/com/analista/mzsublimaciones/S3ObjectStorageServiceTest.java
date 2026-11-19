package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.S3ObjectStorageService;
import com.analista.mzsublimaciones.Storage.StorageProperties;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link S3ObjectStorageService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-06 and CA-07 of [M01].
 */
class S3ObjectStorageServiceTest {

    private S3Client s3Client;
    private S3ObjectStorageService storageService;

    @BeforeEach
    void setUp() {
        s3Client = mock(S3Client.class);
        StorageProperties properties = new StorageProperties(
                "s3",
                null,
                "https://cdn.mz.com",
                new StorageProperties.S3Properties(
                        null,
                        "us-east-1",
                        "mz-sublimaciones-prod",
                        "ak-test",
                        "sk-test",
                        false
                )
        );
        storageService = new S3ObjectStorageService(s3Client, properties);
    }

    @Test
    @DisplayName("CA-06 / CA-07: Delega putObject, getObject y deleteObject a S3Client con bucket y prefijo privado")
    void shouldUploadOpenStreamAndDeleteOnS3Client_whenProviderIsS3() throws IOException {
        // ARRANGE
        byte[] payload = "%PDF-1.4-diseno-cliente".getBytes(StandardCharsets.UTF_8);
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        when(s3Client.getObject(any(GetObjectRequest.class)))
                .thenReturn(new ResponseInputStream<>(
                        GetObjectResponse.builder()
                                .contentType("application/pdf")
                                .contentLength((long) payload.length)
                                .build(),
                        AbortableInputStream.create(new ByteArrayInputStream(payload))
                ));
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenReturn(DeleteObjectResponse.builder().build());

        // ACT
        ObjectUploadResult uploadResult = storageService.upload(
                StorageVisibility.PRIVATE,
                "disenos-clientes",
                "logo.pdf",
                "application/pdf",
                new ByteArrayInputStream(payload),
                payload.length
        );
        byte[] downloadedBytes;
        try (StoredObject stored = storageService.openStream(uploadResult.key())) {
            downloadedBytes = stored.inputStream().readAllBytes();
        }
        storageService.deleteIfExists(uploadResult.key());

        // ASSERT
        assertTrue(uploadResult.key().startsWith("private/disenos-clientes/"));
        assertTrue(uploadResult.key().endsWith(".pdf"));
        assertNull(uploadResult.publicUrl());
        assertArrayEquals(payload, downloadedBytes);

        ArgumentCaptor<PutObjectRequest> putCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(putCaptor.capture(), any(RequestBody.class));
        assertEquals("mz-sublimaciones-prod", putCaptor.getValue().bucket());
        assertEquals(uploadResult.key(), putCaptor.getValue().key());

        ArgumentCaptor<GetObjectRequest> getCaptor = ArgumentCaptor.forClass(GetObjectRequest.class);
        verify(s3Client).getObject(getCaptor.capture());
        assertEquals("mz-sublimaciones-prod", getCaptor.getValue().bucket());
        assertEquals(uploadResult.key(), getCaptor.getValue().key());

        ArgumentCaptor<DeleteObjectRequest> deleteCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(deleteCaptor.capture());
        assertEquals("mz-sublimaciones-prod", deleteCaptor.getValue().bucket());
        assertEquals(uploadResult.key(), deleteCaptor.getValue().key());
    }

    @Test
    @DisplayName("CA-07 / RN-03: Resuelve URL pública en S3 únicamente para objetos bajo public/")
    void shouldResolvePublicUrlOnlyForPublicPrefix_whenUsingS3Storage() {
        // ARRANGE
        String publicKey = "public/productos/taza.png";
        String privateKey = "private/packs-digitales/pack.rar";

        // ACT
        Optional<String> publicUrl = storageService.resolvePublicUrl(publicKey);
        Optional<String> privateUrl = storageService.resolvePublicUrl(privateKey);

        // ASSERT
        assertEquals(Optional.of("https://cdn.mz.com/public/productos/taza.png"), publicUrl);
        assertTrue(privateUrl.isEmpty());
    }

    @ParameterizedTest(name = "CA-07: Rechaza clave insegura {0} antes de invocar S3Client")
    @ValueSource(strings = {
            "../secreto.txt",
            "private/../../etc/passwd",
            "/etc/passwd",
            "sin-prefijo/file.png"
    })
    @DisplayName("CA-07: Valida seguridad de clave antes de llamar a S3Client")
    void shouldThrowIllegalArgumentException_whenS3StorageKeyIsUnsafe(String unsafeKey) {
        // ARRANGE (unsafeKey provided by ValueSource)

        // ACT & ASSERT
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                storageService.openStream(unsafeKey));

        assertNotNull(ex.getMessage());
        assertTrue(ex.getMessage().toLowerCase().contains("inválida"));
        verifyNoInteractions(s3Client);
    }
}
