package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD/AAA para separar los 4 endpoints de la home page y deshabilitar personalización en Básicos, Tazas y Diseños listos.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogoRutasPorCategoriaTest {

    private static final Path CATALOGO_JS_PATH = Path.of("src/main/resources/static/js/modulos/catalogo.js").toAbsolutePath();
    private static final Path DETALLE_JS_PATH = Path.of("src/main/resources/static/js/modulos/detalle-producto.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductoRepository productoRepository;

    @Test
    @DisplayName("RN-HOME-01: Las 4 cards de la home enlazan a /catalogo-personalizado, /catalogo-basicos, /catalogo-tazas y /catalogo-disenos-listos")
    void shouldLinkFourHomeCardsToDedicatedEndpoints_whenHomePageIsRendered() throws Exception {
        // ARRANGE
        var homeReq = get("/");

        // ACT
        ResultActions homeRes = mockMvc.perform(homeReq);

        // ASSERT
        homeRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/catalogo-personalizado\""),
                        containsString("href=\"/catalogo-basicos\""),
                        containsString("href=\"/catalogo-tazas\""),
                        containsString("href=\"/catalogo-disenos-listos\"")
                )));
    }

    @Test
    @DisplayName("RN-CAT-01: Solo /catalogo-personalizado habilita edición/pasos; básicos, tazas y diseños listos omiten personalización")
    void shouldRenderCatalogModesWithOrWithoutCustomizationSteps_whenEachCatalogEndpointIsRequested() throws Exception {
        // ARRANGE & ACT
        ResultActions personalizarRes = mockMvc.perform(get("/catalogo-personalizado"));
        ResultActions basicosRes = mockMvc.perform(get("/catalogo-basicos"));
        ResultActions tazasRes = mockMvc.perform(get("/catalogo-tazas"));
        ResultActions listosRes = mockMvc.perform(get("/catalogo-disenos-listos"));
        ResultActions generalRes = mockMvc.perform(get("/catalogo-general"));

        // ASSERT
        personalizarRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-catalog-mode=\"PERSONALIZAR\""),
                        containsString("data-allow-customization=\"true\""),
                        containsString("class=\"catalog-steps\"")
                )));

        basicosRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-catalog-mode=\"BASICOS\""),
                        containsString("data-allow-customization=\"false\""),
                        containsString("Básicos"),
                        not(containsString("class=\"catalog-steps\"")),
                        not(containsString("catalog-editor-note"))
                )));

        tazasRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-catalog-mode=\"TAZAS\""),
                        containsString("data-allow-customization=\"false\""),
                        containsString("Básicos (tazas)"),
                        not(containsString("class=\"catalog-steps\"")),
                        not(containsString("catalog-editor-note"))
                )));

        listosRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-catalog-mode=\"DISENOS_LISTOS\""),
                        containsString("data-allow-customization=\"false\""),
                        containsString("Diseños listos"),
                        not(containsString("class=\"catalog-steps\"")),
                        not(containsString("catalog-editor-note"))
                )));

        generalRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-catalog-mode=\"DISENOS_LISTOS\""),
                        containsString("data-allow-customization=\"false\""),
                        containsString("Diseños listos"),
                        not(containsString("class=\"catalog-steps\""))
                )));
    }

    @Test
    @DisplayName("RN-CAT-02: Módulos JS filtran por endpoint y mantienen Color + Talle sin editor en Básicos, Tazas y Diseños listos")
    void shouldFilterProductsByCatalogModeAndDisableEditorOnPlainCatalogs_whenNodeModulesEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(CATALOGO_JS_PATH), "Debe existir static/js/modulos/catalogo.js");
        assertTrue(Files.exists(DETALLE_JS_PATH), "Debe existir static/js/modulos/detalle-producto.js");

        String script = """
                const assert = require('assert');
                const Catalogo = require(process.argv[2]);
                const Detalle = require(process.argv[3]);

                assert.strictEqual(typeof Catalogo.resolverModoCatalogo, 'function');
                assert.strictEqual(typeof Catalogo.normalizarEtiquetaSlug, 'function');
                assert.strictEqual(typeof Catalogo.resolverEtiquetaProducto, 'function');
                assert.strictEqual(typeof Catalogo.construirFiltrosDinamicos, 'function');
                assert.strictEqual(typeof Catalogo.filtrarProductosPorModo, 'function');
                assert.strictEqual(typeof Catalogo.toProductCardModel, 'function');
                assert.strictEqual(typeof Detalle.isCatalogCustomizationAllowed, 'function');
                assert.strictEqual(typeof Detalle.resolverComportamientoModal, 'function');

                assert.strictEqual(Catalogo.normalizarEtiquetaSlug('Tote Bag'), 'tote-bag');
                assert.strictEqual(Catalogo.normalizarEtiquetaSlug('Diseño Listo'), 'diseno-listo');

                assert.strictEqual(Catalogo.resolverModoCatalogo('/catalogo-basicos'), 'BASICOS');
                assert.strictEqual(Catalogo.resolverModoCatalogo('/catalogo-tazas'), 'TAZAS');
                assert.strictEqual(Catalogo.resolverModoCatalogo('/catalogo-disenos-listos'), 'DISENOS_LISTOS');
                assert.strictEqual(Catalogo.resolverModoCatalogo('/catalogo-general'), 'DISENOS_LISTOS');
                assert.strictEqual(Catalogo.resolverModoCatalogo('/catalogo-personalizado'), 'PERSONALIZAR');

                const productos = [
                  Catalogo.toProductCardModel({ id: 1, nombre: 'Remera Lisa', precio: 10000, etiqueta: 'Remera', personalizable: true, basico: true, disenoListo: false, remera: true, taza: false, tipo: 'FISICO_PERSONALIZADO', categoriaComercial: 'TEXTIL' }),
                  Catalogo.toProductCardModel({ id: 2, nombre: 'Taza Blanca', precio: 8000, etiqueta: 'Taza', personalizable: true, basico: true, disenoListo: false, remera: false, taza: true, tipo: 'FISICO_PERSONALIZADO', categoriaComercial: 'TAZA' }),
                  Catalogo.toProductCardModel({ id: 3, nombre: 'Pack Cumple', precio: 5000, etiqueta: 'Pack digital', personalizable: false, basico: false, disenoListo: true, tipo: 'DIGITAL_PACK', categoriaComercial: 'DIGITAL' }),
                  Catalogo.toProductCardModel({ id: 4, nombre: 'Buzo Estampado', precio: 25000, etiqueta: 'Buzo', personalizable: false, basico: false, disenoListo: true, tipo: 'FISICO_LISO', categoriaComercial: 'TEXTIL' }),
                  Catalogo.toProductCardModel({ id: 5, nombre: 'Campera Friza', precio: 38000, etiqueta: 'Campera', personalizable: false, basico: true, disenoListo: false, remera: false, taza: false, tipo: 'FISICO_LISO', categoriaComercial: 'TEXTIL' }),
                  Catalogo.toProductCardModel({ id: 6, nombre: 'Taza Mágica', precio: 9500, etiqueta: 'Taza', personalizable: false, basico: false, disenoListo: false, remera: false, taza: true, tipo: 'FISICO_LISO', categoriaComercial: 'TAZA' })
                ];

                assert.deepStrictEqual(Catalogo.filtrarProductosPorModo(productos, 'PERSONALIZAR').map(p => p.id), [1, 2]);
                assert.deepStrictEqual(Catalogo.filtrarProductosPorModo(productos, 'BASICOS').map(p => p.id), [1, 4, 5]);
                assert.deepStrictEqual(Catalogo.filtrarProductosPorModo(productos, 'TAZAS').map(p => p.id), [2, 6]);
                assert.deepStrictEqual(Catalogo.filtrarProductosPorModo(productos, 'DISENOS_LISTOS').map(p => p.id), [3, 4]);

                const filtrosBasicos = Catalogo.construirFiltrosDinamicos(Catalogo.filtrarProductosPorModo(productos, 'BASICOS'));
                assert.deepStrictEqual(filtrosBasicos.map(f => f.slug), ['todos', 'buzo', 'campera', 'remera']);
                assert.strictEqual(filtrosBasicos.find(f => f.slug === 'campera').count, 1);
                assert.strictEqual(productos[4].etiqueta, 'Campera');
                assert.strictEqual(productos[4].etiquetaSlug, 'campera');

                assert.strictEqual(Detalle.isCatalogCustomizationAllowed('/catalogo-personalizado', 'true'), true);
                assert.strictEqual(Detalle.isCatalogCustomizationAllowed('/catalogo-basicos', 'false'), false);
                assert.strictEqual(Detalle.isCatalogCustomizationAllowed('/catalogo-tazas'), false);
                assert.strictEqual(Detalle.isCatalogCustomizationAllowed('/catalogo-disenos-listos'), false);

                const remeraBasica = productos[0];
                const modalPersonalizar = Detalle.resolverComportamientoModal(remeraBasica, true);
                assert.strictEqual(modalPersonalizar.mostrarTecnica, true);
                assert.strictEqual(modalPersonalizar.mostrarVariantes, true);
                assert.strictEqual(modalPersonalizar.irAEditor, true);
                assert.strictEqual(modalPersonalizar.textoBoton, 'Diseñar prenda en el Editor');

                const modalBasicos = Detalle.resolverComportamientoModal(remeraBasica, false);
                assert.strictEqual(modalBasicos.mostrarTecnica, false);
                assert.strictEqual(modalBasicos.mostrarVariantes, true);
                assert.strictEqual(modalBasicos.irAEditor, false);
                assert.strictEqual(modalBasicos.textoBoton, 'Agregar al carrito');
                assert.strictEqual(modalBasicos.tipoCarrito, 'FISICO_LISO');
                assert.strictEqual(modalBasicos.tecnicaInicial, 'NONE');

                const tazaBasica = productos[1];
                const modalTazaPersonalizar = Detalle.resolverComportamientoModal(tazaBasica, true);
                assert.strictEqual(Detalle.esProductoTaza(tazaBasica), true);
                assert.strictEqual(modalTazaPersonalizar.mostrarTecnica, true);
                assert.strictEqual(modalTazaPersonalizar.mostrarSelectorTecnica, false);
                assert.strictEqual(modalTazaPersonalizar.tecnicaInicial, 'SUBLIMACION');
                assert.strictEqual(Detalle.resolverEtiquetaTecnicaSublimacion(tazaBasica), 'Sublimación (única técnica disponible para tazas)');
                assert.strictEqual(Detalle.resolverArticuloProducto(tazaBasica), 'la taza');
                assert.strictEqual(Detalle.resolverEtiquetaColor(tazaBasica, false), 'Color / Modelo');

                const modalTazas = Detalle.resolverComportamientoModal(tazaBasica, false);
                assert.strictEqual(modalTazas.mostrarTecnica, false);
                assert.strictEqual(modalTazas.mostrarSelectorTecnica, false);
                assert.strictEqual(modalTazas.mostrarVariantes, true);
                assert.strictEqual(modalTazas.irAEditor, false);
                assert.strictEqual(modalTazas.tipoCarrito, 'FISICO_LISO');

                const packDigital = productos[2];
                const modalDigital = Detalle.resolverComportamientoModal(packDigital, false);
                assert.strictEqual(modalDigital.mostrarTecnica, false);
                assert.strictEqual(modalDigital.mostrarVariantes, false);
                assert.strictEqual(modalDigital.irAEditor, false);
                assert.strictEqual(modalDigital.tipoCarrito, 'DIGITAL_PACK');
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, CATALOGO_JS_PATH.toString(), DETALLE_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al validar JS de catálogo/modal en Node:\n" + run.output());
    }

    @Test
    @Transactional
    @DisplayName("RN-PRICE-01: Permite cotizar prenda básica sin diseño (tecnica=NONE, tarifa null) a precio liso, pero rechaza SUBLIMACION sin tarifa")
    void shouldQuoteBasicTextilWithoutStampTariff_whenPurchasedPlainWithTecnicaNone() throws Exception {
        // ARRANGE
        Producto remeraBasica = new Producto();
        remeraBasica.setNombre("Remera Lisa Test");
        remeraBasica.setPrecio(10000.0);
        remeraBasica.setPrecioFijo(new BigDecimal("10000.00"));
        remeraBasica.setStock(15);
        remeraBasica.setMinimo(2);
        remeraBasica.setBasico(true);
        remeraBasica.setPersonalizable(true);
        remeraBasica.setRemera(true);
        remeraBasica.setPublicado(true);
        remeraBasica.setActivo(true);
        remeraBasica.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        remeraBasica.setCategoriaComercial(CategoriaProducto.TEXTIL);
        remeraBasica.setTecnicaDefault(TecnicaEstampado.SUBLIMACION);
        Producto saved = productoRepository.save(remeraBasica);

        String cotizarLisaBody = """
                {
                  "items": [
                    {
                      "productoId": %d,
                      "tarifaEstampadoId": null,
                      "insumoBaseId": null,
                      "tecnica": "NONE",
                      "cantidad": 2,
                      "talle": "M",
                      "color": "Blanco"
                    }
                  ]
                }
                """.formatted(saved.getId());

        String cotizarSinTarifaBody = """
                {
                  "items": [
                    {
                      "productoId": %d,
                      "tarifaEstampadoId": null,
                      "insumoBaseId": null,
                      "tecnica": "SUBLIMACION",
                      "cantidad": 2,
                      "talle": "M",
                      "color": "Blanco"
                    }
                  ]
                }
                """.formatted(saved.getId());

        // ACT
        ResultActions okRes = mockMvc.perform(post("/api/publico/carrito/cotizar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cotizarLisaBody));

        ResultActions badRes = mockMvc.perform(post("/api/publico/carrito/cotizar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cotizarSinTarifaBody));

        // ASSERT
        okRes.andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(20000.0))
                .andExpect(jsonPath("$.montoSena50").value(10000.0))
                .andExpect(jsonPath("$.items[0].tecnicaAplicada").value("NONE"))
                .andExpect(jsonPath("$.items[0].acumulaSublimacion").value(true));

        badRes.andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    @DisplayName("CA-06: /api/publico/productos expone talles opcionales y detalle-producto.js oculta talles si el producto no tiene")
    void shouldExposeOptionalTallesInPublicApiAndResolveEmptyForNonApparel_whenRequested() throws Exception {
        // ARRANGE
        String suffix = String.valueOf(System.nanoTime());
        String nombreVaso = "Vaso Chopper Test " + suffix;
        String nombreCampera = "Campera Talles Test " + suffix;

        Producto vaso = new Producto();
        vaso.setNombre(nombreVaso);
        vaso.setDescripcion("Vaso irrompible sin talles");
        vaso.setPrecio(8900.0);
        vaso.setStock(12);
        vaso.setMinimo(2);
        vaso.setUnidad("unid");
        vaso.setCategoria("Básicos");
        vaso.setEtiqueta("Vaso");
        vaso.setBasico(true);
        vaso.setPublicado(true);
        vaso.setActivo(true);
        vaso.setTipo(TipoProducto.FISICO_LISO);
        vaso.setCategoriaComercial(CategoriaProducto.TEXTIL);
        vaso.setTalles(null);
        productoRepository.save(vaso);

        Producto campera = new Producto();
        campera.setNombre(nombreCampera);
        campera.setDescripcion("Campera con talles específicos");
        campera.setPrecio(39000.0);
        campera.setStock(5);
        campera.setMinimo(1);
        campera.setUnidad("unid");
        campera.setCategoria("Básicos");
        campera.setEtiqueta("Campera");
        campera.setBasico(true);
        campera.setPublicado(true);
        campera.setActivo(true);
        campera.setTipo(TipoProducto.FISICO_LISO);
        campera.setCategoriaComercial(CategoriaProducto.TEXTIL);
        campera.setTalles("M,XL,XXL");
        productoRepository.save(campera);

        Path catalogoJsPath = Path.of("src/main/resources/static/js/modulos/catalogo.js").toAbsolutePath();
        Path detalleJsPath = Path.of("src/main/resources/static/js/modulos/detalle-producto.js").toAbsolutePath();

        // ACT
        String responseJson = mockMvc.perform(get("/api/publico/productos?tipo=FISICO_LISO"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String script = """
                const assert = require('assert');
                const Catalogo = require(process.argv[2]);
                const Detalle = require(process.argv[3]);

                const cardVaso = Catalogo.toProductCardModel({ id: 1, nombre: 'Vaso', basico: true, talles: [] });
                const cardCampera = Catalogo.toProductCardModel({ id: 2, nombre: 'Campera', basico: true, talles: ['M', 'XL'] });

                assert.deepStrictEqual(cardVaso.talles, []);
                assert.deepStrictEqual(Detalle.resolverTallesProducto(cardVaso), []);
                assert.deepStrictEqual(cardCampera.talles, ['M', 'XL']);
                assert.deepStrictEqual(Detalle.resolverTallesProducto(cardCampera), ['M', 'XL']);
                """;
        NodeRunResult nodeRes = ejecutarScriptNode(script, catalogoJsPath.toString(), detalleJsPath.toString());

        // ASSERT
        com.fasterxml.jackson.databind.JsonNode root = new com.fasterxml.jackson.databind.ObjectMapper().readTree(responseJson);
        com.fasterxml.jackson.databind.JsonNode vasoNode = null;
        com.fasterxml.jackson.databind.JsonNode camperaNode = null;
        for (com.fasterxml.jackson.databind.JsonNode n : root) {
            if (nombreVaso.equals(n.path("nombre").asText())) vasoNode = n;
            if (nombreCampera.equals(n.path("nombre").asText())) camperaNode = n;
        }
        org.junit.jupiter.api.Assertions.assertNotNull(vasoNode, "El endpoint público debe incluir el vaso creado");
        org.junit.jupiter.api.Assertions.assertNotNull(camperaNode, "El endpoint público debe incluir la campera creada");
        assertEquals(0, vasoNode.path("talles").size(), "El vaso sin talles debe exponer lista vacía");
        assertEquals(java.util.List.of("M", "XL", "XXL"),
                java.util.stream.StreamSupport.stream(camperaNode.path("talles").spliterator(), false)
                        .map(com.fasterxml.jackson.databind.JsonNode::asText)
                        .toList());
        assertEquals(0, nodeRes.exitCode(), "Fallo validando talles opcionales en Node:\n" + nodeRes.output());
    }

    @Test
    @DisplayName("Detalle producto: omite la etiqueta productDetailCat en el modal y en detalle-producto.js")
    void shouldOmitProductDetailCatTag_whenCatalogProductDetailModalRendered() throws Exception {
        // ARRANGE
        var request = get("/catalogo-personalizado");

        // ACT
        ResultActions result = mockMvc.perform(request);
        String detalleJs = Files.readString(DETALLE_JS_PATH);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"productDetailCat\""))));
        org.junit.jupiter.api.Assertions.assertFalse(detalleJs.contains("productDetailCat"),
                "detalle-producto.js no debe referenciar productDetailCat");
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String arg1, String arg2) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-cat-node-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            ProcessBuilder pb = new ProcessBuilder(List.of("node", tempScript.toString(), arg1, arg2));
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            return new NodeRunResult(exitCode, output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
