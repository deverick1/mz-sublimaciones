package com.analista.mzsublimaciones.Dto;

public record DisenoDobleCaraResponse(
        DisenoClienteUploadResponse frente,
        DisenoClienteUploadResponse espalda
) {
}
