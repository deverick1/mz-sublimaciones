package com.analista.mzsublimaciones.dto.response;

public record TallerPublicoDto(
        String address,
        double lat,
        double lng,
        int zoom,
        String openStreetMapUrl,
        String googleMapsUrl
) {
}
