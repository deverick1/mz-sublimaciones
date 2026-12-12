package com.analista.mzsublimaciones.dto.response;

import java.io.IOException;
import java.io.InputStream;

public record StoredObject(
        String key,
        String contentType,
        long sizeBytes,
        InputStream inputStream
) implements AutoCloseable {

    @Override
    public void close() throws IOException {
        if (inputStream != null) {
            inputStream.close();
        }
    }
}
