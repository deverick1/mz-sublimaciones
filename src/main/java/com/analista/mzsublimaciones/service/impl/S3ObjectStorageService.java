package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.config.StorageProperties;
import com.analista.mzsublimaciones.dto.response.ObjectUploadResult;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import com.analista.mzsublimaciones.model.StorageVisibility;
import com.analista.mzsublimaciones.service.ObjectStorageService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
public class S3ObjectStorageService implements ObjectStorageService {

    private final S3Client s3Client;
    private final String bucket;
    private final String publicBaseUrl;

    public S3ObjectStorageService(S3Client s3Client, StorageProperties properties) {
        this.s3Client = Objects.requireNonNull(s3Client, "S3Client es obligatorio.");
        this.bucket = properties != null && properties.s3() != null ? properties.s3().bucket() : null;
        if (this.bucket == null || this.bucket.isBlank()) {
            throw new IllegalStateException("app.storage.s3.bucket es obligatorio cuando el proveedor es s3.");
        }
        this.publicBaseUrl = properties.publicBaseUrl();
    }

    @Override
    public ObjectUploadResult upload(
            StorageVisibility visibility,
            String folder,
            String originalFilename,
            String contentType,
            InputStream content,
            long contentLength
    ) throws IOException {
        Objects.requireNonNull(content, "El stream de contenido no puede ser nulo.");
        String key = StorageKeyValidator.buildKey(visibility, folder, originalFilename);
        String effectiveContentType = StorageKeyValidator.normalizeContentType(contentType);

        RequestBody body;
        long resolvedLength;
        if (contentLength >= 0) {
            body = RequestBody.fromInputStream(content, contentLength);
            resolvedLength = contentLength;
        } else {
            byte[] bytes = content.readAllBytes();
            body = RequestBody.fromBytes(bytes);
            resolvedLength = bytes.length;
        }

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(effectiveContentType)
                .contentLength(resolvedLength)
                .build();

        s3Client.putObject(request, body);
        String publicUrl = resolvePublicUrl(key).orElse(null);
        return new ObjectUploadResult(key, effectiveContentType, resolvedLength, publicUrl);
    }

    @Override
    public StoredObject openStream(String key) {
        String validKey = StorageKeyValidator.validateKey(key);
        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucket)
                .key(validKey)
                .build();

        ResponseInputStream<GetObjectResponse> response = s3Client.getObject(request);
        GetObjectResponse metadata = response.response();
        String contentType = StorageKeyValidator.normalizeContentType(
                metadata != null ? metadata.contentType() : null
        );
        long size = metadata != null && metadata.contentLength() != null
                ? metadata.contentLength()
                : -1L;

        return new StoredObject(validKey, contentType, size, response);
    }

    @Override
    public void deleteIfExists(String key) {
        String validKey = StorageKeyValidator.validateKey(key);
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(validKey)
                .build();
        s3Client.deleteObject(request);
    }

    @Override
    public Optional<String> resolvePublicUrl(String key) {
        return StorageKeyValidator.resolvePublicUrl(key, publicBaseUrl);
    }
}
