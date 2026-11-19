package com.analista.mzsublimaciones.Storage;

public record ObjectUploadResult(
        String key,
        String contentType,
        long sizeBytes,
        String publicUrl
) {
}
