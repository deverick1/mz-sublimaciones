package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.TallerPublicoDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Expone en formato JSON los metadatos públicos de ubicación del taller
 * para clientes móviles y apps externas.
 */
@RestController
@RequestMapping("/api/publico")
public class PublicTallerController {

    private final String businessAddress;
    private final double businessLat;
    private final double businessLng;
    private final int businessMapZoom;

    public PublicTallerController(
            @Value("${app.maps.address:Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina}") String businessAddress,
            @Value("${app.maps.lat:-27.4472927}") double businessLat,
            @Value("${app.maps.lng:-58.9669976}") double businessLng,
            @Value("${app.maps.zoom:17}") int businessMapZoom
    ) {
        this.businessAddress = businessAddress;
        this.businessLat = businessLat;
        this.businessLng = businessLng;
        this.businessMapZoom = businessMapZoom;
    }

    @GetMapping("/taller")
    public TallerPublicoDto obtenerUbicacionTaller() {
        String resolvedAddress = HomeController.normalizeAddress(businessAddress);
        int clampedZoom = Math.max(3, Math.min(19, businessMapZoom));
        return new TallerPublicoDto(
                resolvedAddress,
                businessLat,
                businessLng,
                clampedZoom,
                HomeController.buildOpenStreetMapUrl(businessLat, businessLng, clampedZoom),
                HomeController.buildGoogleMapsSearchUrl(resolvedAddress)
        );
    }
}
