package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.dto.request.CotizacionItemRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.response.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TarifaEstampado;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.TarifaEstampadoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ATDD/TDD (AAA) test suite connecting global heat-press fee ("Bajada de plancha")
 * to both backend {@link PricingEngineService} and frontend "Edición Remera" price breakdown.
 * Covers 1.0x for single-sided textile prints and 1.5x for double-sided ("Frente + espalda") prints.
 */
class PricingBajadaPlanchaTest {

    private static final Path EDITOR_FLUJO_JS_PATH = Path.of("src/main/resources/static/js/modulos/editor-flujo.js")
            .toAbsolutePath();
    private static final Path EDITOR_DISENO_JS_PATH = Path.of("src/main/resources/static/js/editor-diseno.js")
            .toAbsolutePath();

    private ProductoRepository productoRepository;
    private TarifaEstampadoRepository tarifaRepository;
    private InsumoBaseRepository insumoBaseRepository;
    private TarifaEstampadoService tarifaEstampadoService;
    private PricingEngineService pricingEngineService;

    @BeforeEach
    void setUp() {
        productoRepository = mock(ProductoRepository.class);
        tarifaRepository = mock(TarifaEstampadoRepository.class);
        insumoBaseRepository = mock(InsumoBaseRepository.class);
        tarifaEstampadoService = mock(TarifaEstampadoService.class);
        pricingEngineService = new PricingEngineService(
                productoRepository,
                tarifaRepository,
                insumoBaseRepository,
                tarifaEstampadoService
        );
    }

    @ParameterizedTest(name = "{0} '{2}' with global press fee {4} applies {6} -> unit {7}, subtotal {8}")
    @CsvSource({
            "SUBLIMACION, 10000.00, Hoja A4 completa, 5000.00, 2500.00, 2, 2500.00, 17500.00, 35000.00",
            "DTF,         12000.00, Pecho grande,     4000.00, 2500.00, 3, 2500.00, 18500.00, 55500.00",
            "SUBLIMACION, 10000.00, Frente + espalda, 6000.00, 2500.00, 2, 3750.00, 19750.00, 39500.00",
            "DTF,         12000.00, Frente + espalda, 6500.00, 4000.00, 1, 6000.00, 24500.00, 24500.00"
    })
    @DisplayName("Should add 1x press fee for single-sided and 1.5x for double-sided textile prints in server quote")
    void shouldAddConfiguredPressFeeToTextileQuote_whenSingleOrDoubleSidedPrintIsQuoted(
            TecnicaEstampado technique,
            BigDecimal basePrice,
            String stampName,
            BigDecimal stampPrice,
            BigDecimal globalPressFee,
            int quantity,
            BigDecimal expectedPressFee,
            BigDecimal expectedUnitPrice,
            BigDecimal expectedSubtotal
    ) {
        // ARRANGE
        Producto tShirt = buildTextileProduct(1, "Remera Personalizable", basePrice, new BigDecimal("8000.00"), 10);
        TarifaEstampado tariff = buildTariff(10L, technique, CategoriaProducto.TEXTIL, stampName, stampPrice);

        when(productoRepository.findById(1)).thenReturn(Optional.of(tShirt));
        when(tarifaRepository.findById(10L)).thenReturn(Optional.of(tariff));
        when(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha()).thenReturn(globalPressFee);

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, 10L, null, technique, quantity, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoInterna result = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = result.resumenPublico().items().get(0);
        assertEquals(expectedPressFee, item.precioBajadaPlancha());
        assertEquals(expectedUnitPrice, item.precioListaUnitario());
        assertEquals(expectedUnitPrice, item.precioUnitarioAplicado());
        assertEquals(expectedSubtotal, item.subtotal());
        assertEquals(expectedSubtotal, result.total());
    }

    @Test
    @DisplayName("Should apply wholesale discount only on base garment while keeping design and 1.5x press fee")
    void shouldPreserveDesignAndOnePointFivePressFee_whenWholesaleAppliesToDoubleSidedTextile() {
        // ARRANGE
        Producto tShirt = buildTextileProduct(
                2, "Remera Spun Sublimable", new BigDecimal("10000.00"), new BigDecimal("8000.00"), 10);
        TarifaEstampado doubleSidedTariff = buildTariff(
                20L, TecnicaEstampado.SUBLIMACION, CategoriaProducto.TEXTIL, "Frente + espalda", new BigDecimal("6000.00"));

        when(productoRepository.findById(2)).thenReturn(Optional.of(tShirt));
        when(tarifaRepository.findById(20L)).thenReturn(Optional.of(doubleSidedTariff));
        when(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha()).thenReturn(new BigDecimal("2500.00"));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(2, 20L, null, TecnicaEstampado.SUBLIMACION, 10, "L", "Blanco")
        ));

        // ACT
        CotizacionCarritoInterna result = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = result.resumenPublico().items().get(0);
        assertTrue(item.mayoristaAplicado());
        assertEquals(new BigDecimal("3750.00"), item.precioBajadaPlancha());
        assertEquals(new BigDecimal("19750.00"), item.precioListaUnitario());
        assertEquals(new BigDecimal("17750.00"), item.precioUnitarioAplicado());
        assertEquals(new BigDecimal("20000.00"), item.ahorroLinea());
        assertEquals(new BigDecimal("177500.00"), item.subtotal());
    }

    @Test
    @DisplayName("Should not add press fee when quoting customized mug (TAZA)")
    void shouldNotAddPressFee_whenQuotingCustomizedMug() {
        // ARRANGE
        Producto mug = new Producto();
        mug.setId(3);
        mug.setNombre("Taza Cerámica Sublimable");
        mug.setActivo(true);
        mug.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        mug.setCategoriaComercial(CategoriaProducto.TAZA);
        mug.setPrecioFijo(new BigDecimal("8000.00"));
        mug.setPrecio(8000.0);
        mug.setStock(20);

        TarifaEstampado mugTariff = buildTariff(
                30L, TecnicaEstampado.SUBLIMACION, CategoriaProducto.TAZA, "Envolvente", new BigDecimal("2000.00"));

        when(productoRepository.findById(3)).thenReturn(Optional.of(mug));
        when(tarifaRepository.findById(30L)).thenReturn(Optional.of(mugTariff));
        when(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha()).thenReturn(new BigDecimal("2500.00"));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(3, 30L, null, TecnicaEstampado.SUBLIMACION, 2, null, "Blanco")
        ));

        // ACT
        CotizacionCarritoInterna result = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = result.resumenPublico().items().get(0);
        assertEquals(new BigDecimal("0.00"), item.precioBajadaPlancha());
        assertEquals(new BigDecimal("10000.00"), item.precioUnitarioAplicado());
        assertEquals(new BigDecimal("20000.00"), item.subtotal());
    }

    @ParameterizedTest(name = "Non-printed product type {0} does not add press fee")
    @CsvSource({
            "FISICO_LISO,         TEXTIL,  10000.00",
            "FISICO_PERSONALIZADO,TEXTIL,  10000.00",
            "DIGITAL_PACK,        DIGITAL,  5000.00"
    })
    @DisplayName("Should not add press fee for plain garments or digital packs")
    void shouldNotAddPressFee_whenProductHasNoStampTariff(
            TipoProducto productType,
            CategoriaProducto category,
            BigDecimal price
    ) {
        // ARRANGE
        Producto product = new Producto();
        product.setId(4);
        product.setNombre("Producto Sin Estampa");
        product.setActivo(true);
        product.setTipo(productType);
        product.setCategoriaComercial(category);
        product.setBasico(productType == TipoProducto.FISICO_PERSONALIZADO);
        product.setPrecioFijo(price);
        product.setPrecio(price.doubleValue());
        product.setStock(20);

        when(productoRepository.findById(4)).thenReturn(Optional.of(product));
        when(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha()).thenReturn(new BigDecimal("2500.00"));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(4, null, null, TecnicaEstampado.NONE, 1, null, null)
        ));

        // ACT
        CotizacionCarritoInterna result = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = result.resumenPublico().items().get(0);
        assertEquals(new BigDecimal("0.00"), item.precioBajadaPlancha());
        assertEquals(price, item.precioUnitarioAplicado());
    }

    @Test
    @DisplayName("Should handle zero configured press fee cleanly without errors")
    void shouldComputeBasePlusDesignOnly_whenConfiguredPressFeeIsZero() {
        // ARRANGE
        Producto tShirt = buildTextileProduct(5, "Remera Algodón", new BigDecimal("10000.00"), null, null);
        TarifaEstampado tariff = buildTariff(
                50L, TecnicaEstampado.DTF, CategoriaProducto.TEXTIL, "Frente + espalda", new BigDecimal("5000.00"));

        when(productoRepository.findById(5)).thenReturn(Optional.of(tShirt));
        when(tarifaRepository.findById(50L)).thenReturn(Optional.of(tariff));
        when(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha()).thenReturn(new BigDecimal("0.00"));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(5, 50L, null, TecnicaEstampado.DTF, 1, "M", "Negro")
        ));

        // ACT
        CotizacionCarritoInterna result = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = result.resumenPublico().items().get(0);
        assertEquals(new BigDecimal("0.00"), item.precioBajadaPlancha());
        assertEquals(new BigDecimal("15000.00"), item.precioUnitarioAplicado());
    }

    @ParameterizedTest(name = "EditorFlujo: {1} with global press fee {3} -> applied {4}, factor {5}, total {7}")
    @CsvSource(
            delimiter = '|',
            value = {
                    "10000 | Logo bolsillo    |  900 | 2500 | 2500 | 1   | Bajada de plancha        | 13400",
                    "12000 | Hoja A4          | 3500 | 2500 | 2500 | 1   | Bajada de plancha        | 18000",
                    "10000 | Frente + espalda | 6000 | 2500 | 3750 | 1.5 | Bajada de plancha (1,5×) | 19750",
                    "12000 | Frente + espalda | 6500 | 3200 | 4800 | 1.5 | Bajada de plancha (1,5×) | 23300"
            }
    )
    @DisplayName("Should calculate editor breakdown with 1x or 1.5x press fee for customized t-shirts")
    void shouldCalculateEditorBreakdownWithPressFee_whenEditingCustomizedTShirt(
            double basePrice,
            String stampName,
            double stampPrice,
            double globalPressFee,
            double expectedPressFee,
            double expectedFactor,
            String expectedPressLabel,
            double expectedTotal
    ) throws Exception {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_FLUJO_JS_PATH), "Expected editor-flujo.js to exist");
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[1]);
                const basePrice = Number(process.argv[2]);
                const stampName = process.argv[3];
                const stampPrice = Number(process.argv[4]);
                const globalPressFee = Number(process.argv[5]);
                const expectedPressFee = Number(process.argv[6]);
                const expectedFactor = Number(process.argv[7]);
                const expectedPressLabel = process.argv[8];
                const expectedTotal = Number(process.argv[9]);

                const desglose = EditorFlujo.calcularDesglosePrecioEditor(
                  {
                    nombre: 'Remera Personalizable',
                    categoriaComercial: 'TEXTIL',
                    remera: true,
                    taza: false,
                    precioBase: basePrice
                  },
                  {
                    id: 1,
                    nombreEstampa: stampName,
                    precioTramo1: stampPrice
                  },
                  globalPressFee
                );

                assert.strictEqual(desglose.aplicaBajadaPlancha, true);
                assert.strictEqual(desglose.factorBajadaPlancha, expectedFactor);
                assert.strictEqual(desglose.precioBajadaPlancha, expectedPressFee);
                assert.strictEqual(desglose.etiquetaBajadaPlancha, expectedPressLabel);
                assert.strictEqual(desglose.precioTotal, expectedTotal);
                assert.strictEqual(desglose.tieneDesglose, true);
                """;

        // ACT
        NodeRunResult result = runNodeScript(
                script,
                EDITOR_FLUJO_JS_PATH.toString(),
                String.valueOf(basePrice),
                stampName,
                String.valueOf(stampPrice),
                String.valueOf(globalPressFee),
                String.valueOf(expectedPressFee),
                String.valueOf(expectedFactor),
                expectedPressLabel,
                String.valueOf(expectedTotal)
        );

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected EditorFlujo breakdown to include press fee:\n" + result.output());
    }

    @Test
    @DisplayName("Should not apply press fee in EditorFlujo when editing a mug (TAZA)")
    void shouldNotApplyPressFeeInEditorBreakdown_whenEditingMug() throws Exception {
        // ARRANGE
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[1]);

                const desglose = EditorFlujo.calcularDesglosePrecioEditor(
                  {
                    nombre: 'Taza Cerámica',
                    categoriaComercial: 'TAZA',
                    remera: false,
                    taza: true,
                    precioBase: 8000
                  },
                  {
                    id: 11,
                    nombreEstampa: 'Envolvente',
                    precioTramo1: 2000
                  },
                  2500
                );

                assert.strictEqual(desglose.aplicaBajadaPlancha, false);
                assert.strictEqual(desglose.precioBajadaPlancha, 0);
                assert.strictEqual(desglose.precioTotal, 10000);
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, EDITOR_FLUJO_JS_PATH.toString());

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected mug editor breakdown to exclude press fee:\n" + result.output());
    }

    @ParameterizedTest(name = "Invalid press fee input '{0}' normalizes to 0 safely")
    @ValueSource(strings = {"null", "undefined", "NaN", "-500", "abc"})
    @DisplayName("Should normalize invalid or negative press fee values to zero without throwing in EditorFlujo")
    void shouldNormalizeInvalidPressFeeToZero_whenInputIsInvalid(String rawExpression) throws Exception {
        // ARRANGE
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[1]);
                const rawExpr = process.argv[2];
                const rawVal = rawExpr === 'null' ? null
                  : rawExpr === 'undefined' ? undefined
                  : rawExpr === 'NaN' ? NaN
                  : rawExpr === '-500' ? -500
                  : rawExpr;

                assert.doesNotThrow(() => {
                  const desglose = EditorFlujo.calcularDesglosePrecioEditor(
                    {
                      nombre: 'Remera',
                      categoriaComercial: 'TEXTIL',
                      remera: true,
                      precioBase: 10000
                    },
                    {
                      id: 1,
                      nombreEstampa: 'Logo bolsillo',
                      precioTramo1: 1500
                    },
                    rawVal
                  );
                  assert.strictEqual(desglose.precioBajadaPlancha, 0);
                  assert.strictEqual(desglose.precioTotal, 11500);
                });
                """;

        // ACT
        NodeRunResult result = runNodeScript(script, EDITOR_FLUJO_JS_PATH.toString(), rawExpression);

        // ASSERT
        assertEquals(0, result.exitCode(), "Expected invalid press fee inputs to normalize safely:\n" + result.output());
    }

    @Test
    @DisplayName("Should fetch /api/publico/tarifas/bajada-plancha and render + Bajada de plancha row in editor-diseno.js")
    void shouldFetchGlobalPressFeeAndRenderBreakdownRow_whenEditorDisenoScriptIsInspected() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_DISENO_JS_PATH), "Expected editor-diseno.js to exist");

        // ACT
        String editorJs = Files.readString(EDITOR_DISENO_JS_PATH, StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(editorJs.contains("/api/publico/tarifas/bajada-plancha"),
                "editor-diseno.js must fetch the global press fee from /api/publico/tarifas/bajada-plancha");
        assertTrue(editorJs.contains("aplicaBajadaPlancha"),
                "editor-diseno.js must check aplicaBajadaPlancha before rendering press fee line");
        assertTrue(editorJs.contains("etiquetaBajadaPlancha"),
                "editor-diseno.js must render the press fee breakdown label (+ Bajada de plancha)");
        assertTrue(editorJs.contains("precioBajadaPlancha"),
                "editor-diseno.js must pass and persist precioBajadaPlancha");
    }

    private Producto buildTextileProduct(
            int id,
            String name,
            BigDecimal retailPrice,
            BigDecimal wholesalePrice,
            Integer minWholesale
    ) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(name);
        p.setActivo(true);
        p.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        p.setCategoriaComercial(CategoriaProducto.TEXTIL);
        p.setPrecioFijo(retailPrice);
        p.setPrecio(retailPrice.doubleValue());
        p.setPrecioMayorista(wholesalePrice != null ? wholesalePrice.doubleValue() : null);
        p.setCantidadMinimaMayorista(minWholesale);
        p.setStock(50);
        return p;
    }

    private TarifaEstampado buildTariff(
            Long id,
            TecnicaEstampado technique,
            CategoriaProducto category,
            String stampName,
            BigDecimal price
    ) {
        TarifaEstampado t = new TarifaEstampado();
        t.setId(id);
        t.setTecnica(technique);
        t.setCategoriaProducto(category);
        t.setNombreEstampa(stampName);
        t.setMedidaCm("21 x 29.7");
        t.setCostoInsumoTotal(new BigDecimal("1000.00"));
        t.setPrecioTramo1(price);
        t.setActivo(true);
        return t;
    }

    private NodeRunResult runNodeScript(String script, String... args) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add("node");
        cmd.add("-e");
        cmd.add(script);
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new NodeRunResult(exitCode, output);
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
