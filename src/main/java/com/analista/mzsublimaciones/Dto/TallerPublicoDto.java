package com.analista.mzsublimaciones.Dto;

public record TallerPublicoDto(
        String address,
        double lat,
        double lng,
        int zoom,
        String openStreetMapUrl,
        String googleMapsUrl
) {
}
