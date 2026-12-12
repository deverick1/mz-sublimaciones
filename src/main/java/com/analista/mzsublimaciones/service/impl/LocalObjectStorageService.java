package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.config.StorageProperties;
import com.analista.mzsublimaciones.dto.response.ObjectUploadResult;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import com.analista.mzsublimaciones.model.StorageVisibility;
import com.analista.mzsublimaciones.service.ObjectStorageService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalObjectStorageService implements ObjectStorageService {

    private final Path baseDirectory;
    private final String publicBaseUrl;

    public LocalObjectStorageService(StorageProperties properties) {
        String configuredDir = properties != null && properties.localDirectory() != null && !properties.localDirectory().isBlank()
                ? properties.localDirectory()
                : "./data/storage";
        this.baseDirectory = Path.of(configuredDir).toAbsolutePath().normalize();
        this.publicBaseUrl = properties != null && properties.publicBaseUrl() != null && !properties.publicBaseUrl().isBlank()
                ? properties.publicBaseUrl()
                : "/storage";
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
        Path target = resolvePath(key);
        Files.createDirectories(target.getParent());
        Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        long actualSize = Files.size(target);
        String effectiveContentType = StorageKeyValidator.normalizeContentType(contentType);
        String publicUrl = resolvePublicUrl(key).orElse(null);
        return new ObjectUploadResult(key, effectiveContentType, actualSize, publicUrl);
    }

    @Override
    public StoredObject openStream(String key) throws IOException {
        String validKey = StorageKeyValidator.validateKey(key);
        Path target = resolvePath(validKey);
        if (!Files.exists(target) || Files.isDirectory(target)) {
            throw new NoSuchFileException(validKey);
        }
        String detectedType = Files.probeContentType(target);
        String contentType = StorageKeyValidator.normalizeContentType(detectedType);
        long size = Files.size(target);
        return new StoredObject(validKey, contentType, size, Files.newInputStream(target));
    }

    @Override
    public void deleteIfExists(String key) throws IOException {
        String validKey = StorageKeyValidator.validateKey(key);
        Path target = resolvePath(validKey);
        Files.deleteIfExists(target);
    }

    @Override
    public Optional<String> resolvePublicUrl(String key) {
        return StorageKeyValidator.resolvePublicUrl(key, publicBaseUrl);
    }

    private Path resolvePath(String validKey) {
        Path resolved = baseDirectory.resolve(validKey).normalize();
        if (!resolved.startsWith(baseDirectory)) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida: " + validKey);
        }
        return resolved;
    }
}
