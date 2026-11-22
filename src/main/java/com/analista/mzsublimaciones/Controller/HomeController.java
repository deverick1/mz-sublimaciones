package com.analista.mzsublimaciones.Controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Controller
public class HomeController {

    private static final String DEFAULT_BUSINESS_ADDRESS = "Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina";
    private static final String MAPS_ATTRIBUTION_ID = "gmp_git_agentskills_v1";

    @Value("${app.maps.api-key:}")
    private String googleMapsApiKey;

    @Value("${app.maps.address:Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina}")
    private String businessAddress;

    @Value("${app.maps.lat:-27.4472927}")
    private double businessLat;

    @Value("${app.maps.lng:-58.9669976}")
    private double businessLng;

    @Value("${app.maps.zoom:17}")
    private int businessMapZoom;

    // Página principal (Landing)
    @GetMapping("/")
    public String inicio(Model model) {
        String resolvedAddress = normalizeAddress(businessAddress);
        String cleanApiKey = googleMapsApiKey != null ? googleMapsApiKey.trim() : "";
        int clampedZoom = Math.max(3, Math.min(19, businessMapZoom));
        model.addAttribute("businessAddress", resolvedAddress);
        model.addAttribute("businessLat", businessLat);
        model.addAttribute("businessLng", businessLng);
        model.addAttribute("businessMapZoom", clampedZoom);
        model.addAttribute("openStreetMapUrl", buildOpenStreetMapUrl(businessLat, businessLng, clampedZoom));
        model.addAttribute("googleMapsApiKey", cleanApiKey);
        model.addAttribute("googleMapsConfigured", !cleanApiKey.isEmpty());
        model.addAttribute("googleMapsEmbedUrl", buildGoogleMapsEmbedUrl(cleanApiKey, resolvedAddress));
        model.addAttribute("googleMapsExternalUrl", buildGoogleMapsSearchUrl(resolvedAddress));
        return "tienda/inicio";
    }

    public static String normalizeAddress(String address) {
        return (address == null || address.isBlank()) ? DEFAULT_BUSINESS_ADDRESS : address.trim();
    }

    public static String buildOpenStreetMapUrl(double lat, double lng, int zoom) {
        int safeZoom = Math.max(3, Math.min(19, zoom));
        return String.format(
                Locale.ROOT,
                "https://www.openstreetmap.org/?mlat=%.7f&mlon=%.7f#map=%d/%.7f/%.7f",
                lat, lng, safeZoom, lat, lng
        );
    }

    public static String buildGoogleMapsEmbedUrl(String apiKey, String address) {
        if (apiKey == null || apiKey.isBlank()) {
            return null;
        }
        String encodedKey = URLEncoder.encode(apiKey.trim(), StandardCharsets.UTF_8);
        String encodedQuery = URLEncoder.encode(normalizeAddress(address), StandardCharsets.UTF_8);
        return "https://www.google.com/maps/embed/v1/place?key=" + encodedKey
                + "&q=" + encodedQuery
                + "&language=es&region=AR&solution_id=" + MAPS_ATTRIBUTION_ID;
    }

    public static String buildGoogleMapsSearchUrl(String address) {
        String encodedQuery = URLEncoder.encode(normalizeAddress(address), StandardCharsets.UTF_8);
        return "https://www.google.com/maps/search/?api=1&query=" + encodedQuery;
    }

    @GetMapping("/catalogo-personalizado")
    public String catalogoPersonalizado(Model model) {
        return renderCatalogo(
                model,
                "PERSONALIZAR",
                true,
                "Personalizar — MZ Sublimaciones",
                "Personalizar",
                "Elegí la prenda, subí tu diseño y mirá cómo queda antes de pedir.",
                "1. Elegí el producto"
        );
    }

    @GetMapping("/catalogo-basicos")
    public String catalogoBasicos(Model model) {
        return renderCatalogo(
                model,
                "BASICOS",
                false,
                "Básicos — MZ Sublimaciones",
                "Básicos",
                "Prendas lisas, sin estampa. Elegí color y talle para comprar directo.",
                "Prendas lisas disponibles"
        );
    }

    @GetMapping("/catalogo-tazas")
    public String catalogoTazas(Model model) {
        return renderCatalogo(
                model,
                "TAZAS",
                false,
                "Básicos (tazas) — MZ Sublimaciones",
                "Básicos (tazas)",
                "Tazas, vasos y rígidos sin estampa. Elegí el modelo y agregalo al carrito.",
                "Tazas y rígidos disponibles"
        );
    }

    @GetMapping({"/catalogo-disenos-listos", "/catalogo-general"})
    public String catalogoDisenosListos(Model model) {
        return renderCatalogo(
                model,
                "DISENOS_LISTOS",
                false,
                "Diseños listos — MZ Sublimaciones",
                "Diseños listos",
                "Prendas ya estampadas, papelería y packs listos para comprar.",
                "Diseños listos disponibles"
        );
    }

    @GetMapping("/tienda")
    public String tienda() {
        return "redirect:/catalogo-personalizado";
    }

    // Carrito de compras (Paso 3)
    @GetMapping("/carrito")
    public String carrito() {
        return "tienda/carrito";
    }

    // Editor online (Paso 2)
    @GetMapping("/editor")
    public String editor() {
        return "tienda/editor-diseno";
    }

    // Panel de administración
    @GetMapping("/admin")
    public String admin() {
        return "admin/panelGestion/panel-gestion";
    }

    // Perfil del cliente
    @GetMapping("/perfil")
    public String perfil() {
        return "tienda/mi-perfil";
    }

    private String renderCatalogo(
            Model model,
            String mode,
            boolean personalizable,
            String pageTitle,
            String heading,
            String subtitle,
            String panelTitle
    ) {
        model.addAttribute("catalogMode", mode);
        model.addAttribute("catalogPersonalizable", personalizable);
        model.addAttribute("catalogPageTitle", pageTitle);
        model.addAttribute("catalogHeading", heading);
        model.addAttribute("catalogSubtitle", subtitle);
        model.addAttribute("catalogPanelTitle", panelTitle);
        return "tienda/catalogo";
    }
}
