package com.analista.mzsublimaciones.dto.response;

public record ObjectUploadResult(
        String key,
        String contentType,
        long sizeBytes,
        String publicUrl
) {
}
