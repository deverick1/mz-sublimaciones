package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD (AAA) para la Fase 4 del Plan de Modernización UI & Frontend:
 * - Presupuesto de peso de imágenes (<= 200 KB c/u) + variantes WebP y AVIF
 * - Entrega responsive <picture> + srcset + sizes en Home y cabecera (LCP eager + fetchpriority="high", below-the-fold lazy)
 * - Critical Rendering Path no bloqueante (leaflet.css diferido con media="print" + scripts con defer)
 * - Skeleton estable en /perfil para evitar CLS y pantalla en blanco
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendModernizacionFase4Test {

    private static final Path IMG_DIR = Path.of("src/main/resources/static/img").toAbsolutePath();
    private static final Path MAPA_TALLER_JS_PATH = Path.of("src/main/resources/static/js/modulos/mapa-taller.js").toAbsolutePath();
    private static final Path PERFIL_CSS_PATH = Path.of("src/main/resources/static/css/perfil.css").toAbsolutePath();
    private static final long MAX_IMAGE_BYTES = 200L * 1024L;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("F4-IMG-01: Todas las imágenes estáticas cumplen presupuesto <= 200 KB y existen variantes WebP/AVIF")
    void shouldMeetImageWeightBudgetAndProvideModernFormats_whenStaticImgDirectoryIsScanned() throws IOException {
        // ARRANGE
        List<String> oversized = new ArrayList<>();
        List<String> expectedVariants = List.of(
                "personalizar-480.webp", "personalizar-800.webp", "personalizar-480.avif", "personalizar-800.avif",
                "basicos-480.webp", "basicos-800.webp", "basicos-480.avif", "basicos-800.avif",
                "basicos-tazas-480.webp", "basicos-tazas-800.webp", "basicos-tazas-480.avif", "basicos-tazas-800.avif",
                "listos-480.webp", "listos-800.webp", "listos-480.avif", "listos-800.avif",
                "logo-mz-96.webp", "logo-mz-96.avif"
        );

        // ACT
        try (Stream<Path> stream = Files.walk(IMG_DIR)) {
            stream.filter(Files::isRegularFile).forEach(file -> {
                try {
                    long size = Files.size(file);
                    if (size > MAX_IMAGE_BYTES) {
                        oversized.add(IMG_DIR.relativize(file) + " (" + (size / 1024) + " KB)");
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }

        // ASSERT
        assertEquals(List.of(), oversized,
                "Ninguna imagen en static/img/ debe superar 200 KB: " + oversized);
        for (String variant : expectedVariants) {
            Path p = IMG_DIR.resolve(variant);
            assertTrue(Files.exists(p) && Files.size(p) > 0,
                    "Debe existir la variante moderna optimizada: " + variant);
        }
    }

    @Test
    @DisplayName("F4-PICTURE-01: Home y Cabecera entregan imágenes responsive con <picture>, AVIF/WebP, srcset, sizes y prioridad LCP correcta")
    void shouldServeResponsivePictureElementsWithProperLcpPriority_whenHomeIsRendered() throws Exception {
        // ARRANGE & ACT
        String homeHtml = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT — Cabecera con logo-mz-96 WebP/AVIF
        assertTrue(homeHtml.contains("logo-mz-96.avif") && homeHtml.contains("logo-mz-96.webp"),
                "cabecera.html debe servir logo-mz-96 en AVIF y WebP dentro de <picture>");

        // ASSERT — Home con <picture>, AVIF, WebP, srcset y sizes
        assertTrue(homeHtml.contains("<picture>"), "inicio.html debe usar <picture> para negociación de formato");
        assertTrue(homeHtml.contains("type=\"image/avif\""), "inicio.html debe ofrecer fuentes AVIF");
        assertTrue(homeHtml.contains("type=\"image/webp\""), "inicio.html debe ofrecer fuentes WebP");
        assertTrue(homeHtml.contains("personalizar-800.webp 800w") && homeHtml.contains("sizes="),
                "inicio.html debe declarar srcset con descriptores de ancho y sizes");
        assertTrue(homeHtml.contains("listos-800.webp 800w"),
                "La tarjeta Diseños listos debe ofrecer listos-800.webp");
        assertTrue(homeHtml.contains("fetchpriority=\"high\""),
                "La imagen LCP del hero debe conservar fetchpriority=\"high\"");
        assertTrue(homeHtml.contains("loading=\"lazy\"") && homeHtml.contains("decoding=\"async\""),
                "Las imágenes debajo del pliegue deben usar loading=\"lazy\" y decoding=\"async\"");

        // ASSERT — El bloque LCP del hero NO tiene loading="lazy"
        int heroIdx = homeHtml.indexOf("hero-showcase-main");
        int thumbsIdx = homeHtml.indexOf("hero-showcase-thumbs");
        assertTrue(heroIdx > 0 && thumbsIdx > heroIdx);
        String heroMainBlock = homeHtml.substring(heroIdx, thumbsIdx);
        assertFalse(heroMainBlock.contains("loading=\"lazy\""),
                "La imagen LCP del hero no debe llevar loading=\"lazy\"");
    }

    @Test
    @DisplayName("F4-CRP-01: leaflet.css carga sin bloquear el render (media=\"print\" + activación en mapa-taller.js)")
    void shouldDeferLeafletStylesheetWithoutRenderBlocking_whenHomeIsRendered() throws Exception {
        // ARRANGE
        String mapaJs = Files.readString(MAPA_TALLER_JS_PATH, StandardCharsets.UTF_8);

        // ACT
        String homeHtml = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(homeHtml.contains("id=\"leafletCssLink\"") && homeHtml.contains("media=\"print\""),
                "inicio.html debe diferir leaflet.css con id=\"leafletCssLink\" y media=\"print\"");
        assertTrue(homeHtml.contains("<noscript><link rel=\"stylesheet\" href=\"https://unpkg.com/leaflet@1.9.4/dist/leaflet.css\""),
                "inicio.html debe incluir fallback <noscript> para leaflet.css");
        assertTrue(mapaJs.contains("leafletCssLink") && mapaJs.contains("media = 'all'"),
                "mapa-taller.js debe activar leafletCssLink (media = 'all') al preparar el mapa");
    }

    @ParameterizedTest(name = "F4-DEFER-01: Ruta {0} marca todos sus <script src=...> con defer")
    @ValueSource(strings = {"/", "/catalogo-personalizado", "/carrito", "/perfil", "/editor", "/admin"})
    @DisplayName("F4-DEFER-01: Todas las vistas cargan sus scripts externos y locales con defer (0 scripts bloqueantes)")
    void shouldMarkAllExternalAndLocalSrcScriptsWithDefer_whenRoutesAreRendered(String route) throws Exception {
        // ARRANGE
        Pattern scriptWithSrc = Pattern.compile("<script\\b[^>]*\\bsrc=\"[^\"]+\"[^>]*>", Pattern.CASE_INSENSITIVE);

        // ACT
        String html = mockMvc.perform(get(route))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        Matcher matcher = scriptWithSrc.matcher(html);
        int totalSrcScripts = 0;
        List<String> blockingScripts = new ArrayList<>();
        while (matcher.find()) {
            totalSrcScripts++;
            String tag = matcher.group();
            boolean isBootSync = tag.contains("/js/core/boot-ui.js");
            if (!isBootSync && !tag.contains("defer") && !tag.contains("async") && !tag.contains("type=\"module\"")) {
                blockingScripts.add(tag);
            }
        }
        assertTrue(totalSrcScripts > 0, "La ruta " + route + " debe cargar scripts");
        assertEquals(List.of(), blockingScripts,
                "La ruta " + route + " no debe tener <script src=...> bloqueantes sin defer: " + blockingScripts);
    }

    @Test
    @DisplayName("F4-PERFIL-CLS-01: /perfil incluye skeleton inicial estable dentro de #perfilRoot y estilos en perfil.css")
    void shouldRenderStableLoadingSkeletonOnPerfil_whenPerfilRouteIsRequested() throws Exception {
        // ARRANGE
        String perfilCss = Files.readString(PERFIL_CSS_PATH, StandardCharsets.UTF_8);

        // ACT & ASSERT
        mockMvc.perform(get("/perfil"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"perfilRoot\""),
                        containsString("class=\"perfil-skeleton\""),
                        containsString("aria-busy=\"true\""),
                        containsString("perfil-skeleton__kpi")
                )));

        assertTrue(perfilCss.contains(".perfil-skeleton") && perfilCss.contains(".perfil-skeleton__kpi"),
                "perfil.css debe definir estilos estables para .perfil-skeleton");
    }
}
