package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.ObjectUploadResult;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import com.analista.mzsublimaciones.model.StorageVisibility;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public interface ObjectStorageService {

    ObjectUploadResult upload(
            StorageVisibility visibility,
            String folder,
            String originalFilename,
            String contentType,
            InputStream content,
            long contentLength
    ) throws IOException;

    StoredObject openStream(String key) throws IOException;

    /**
     * Operación idempotente: no falla si el objeto ya fue eliminado.
     */
    void deleteIfExists(String key) throws IOException;

    /**
     * Retorna URL pública únicamente para claves bajo prefijo "public/".
     * Para claves "private/" retorna siempre Optional.empty().
     */
    Optional<String> resolvePublicUrl(String key);
}
