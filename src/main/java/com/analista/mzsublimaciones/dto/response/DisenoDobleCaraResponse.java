package com.analista.mzsublimaciones.dto.response;

public record DisenoDobleCaraResponse(
        DisenoClienteUploadResponse frente,
        DisenoClienteUploadResponse espalda
) {
}
