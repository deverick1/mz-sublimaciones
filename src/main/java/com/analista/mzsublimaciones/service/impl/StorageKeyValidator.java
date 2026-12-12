package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.model.StorageVisibility;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Utilidad compartida para construir y validar claves de Object Storage
 * evitando Path Traversal y garantizando segregación entre objetos públicos y privados.
 */
final class StorageKeyValidator {

    private static final String PUBLIC_PREFIX = StorageVisibility.PUBLIC.getPrefix() + "/";
    private static final String PRIVATE_PREFIX = StorageVisibility.PRIVATE.getPrefix() + "/";

    private StorageKeyValidator() {
    }

    static String validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida: clave vacía.");
        }
        String trimmed = key.trim();
        if (trimmed.startsWith("/")
                || trimmed.contains("\\")
                || trimmed.contains("..")
                || trimmed.contains("\0")) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida: " + key);
        }
        if (!trimmed.startsWith(PUBLIC_PREFIX) && !trimmed.startsWith(PRIVATE_PREFIX)) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida: " + key);
        }
        String[] segments = trimmed.split("/", -1);
        if (segments.length < 3) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida: " + key);
        }
        for (String segment : segments) {
            if (segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                throw new IllegalArgumentException("Clave de almacenamiento inválida: " + key);
            }
        }
        return trimmed;
    }

    static String buildKey(StorageVisibility visibility, String folder, String originalFilename) {
        if (visibility == null) {
            throw new IllegalArgumentException("La visibilidad de almacenamiento es obligatoria.");
        }
        String cleanFolder = sanitizeFolder(folder);
        String extension = extractSafeExtension(originalFilename);
        return visibility.getPrefix() + "/" + cleanFolder + "/" + UUID.randomUUID() + extension;
    }

    static Optional<String> resolvePublicUrl(String key, String publicBaseUrl) {
        String validKey = validateKey(key);
        if (!validKey.startsWith(PUBLIC_PREFIX)) {
            return Optional.empty();
        }
        String base = (publicBaseUrl == null || publicBaseUrl.isBlank())
                ? "/storage"
                : publicBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return Optional.of(base + "/" + validKey);
    }

    static String normalizeContentType(String contentType) {
        return (contentType == null || contentType.isBlank())
                ? "application/octet-stream"
                : contentType.trim();
    }

    private static String sanitizeFolder(String folder) {
        if (folder == null || folder.isBlank()) {
            return "general";
        }
        String sanitized = folder.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_-]", "-")
                .replaceAll("^-+|-+$", "");
        return sanitized.isBlank() ? "general" : sanitized;
    }

    private static String extractSafeExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "";
        }
        String normalized = originalFilename.replace('\\', '/');
        String filename = normalized.substring(normalized.lastIndexOf('/') + 1);
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        String ext = filename.substring(dotIndex).toLowerCase(Locale.ROOT);
        return ext.matches("\\.[a-z0-9]{1,10}") ? ext : "";
    }
}
