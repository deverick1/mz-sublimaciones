package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.Dto.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.Dto.CotizacionItemRequest;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.TramoSublimacion;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.TarifaEstampadoRepository;
import com.analista.mzsublimaciones.Service.PricingEngineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link PricingEngineService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01, CA-02, CA-03, CA-04 and Business Rules RN-01 to RN-04 of [M03].
 */
class PricingEngineServiceTest {

    private ProductoRepository productoRepository;
    private TarifaEstampadoRepository tarifaRepository;
    private InsumoBaseRepository insumoBaseRepository;
    private PricingEngineService pricingEngineService;

    @BeforeEach
    void setUp() {
        productoRepository = mock(ProductoRepository.class);
        tarifaRepository = mock(TarifaEstampadoRepository.class);
        insumoBaseRepository = mock(InsumoBaseRepository.class);
        pricingEngineService = new PricingEngineService(
                productoRepository,
                tarifaRepository,
                insumoBaseRepository
        );
    }

    @ParameterizedTest(name = "CA-01: Sublimación \"{0}\" x{1}u -> ${6} ({9}, faltan {10})")
    @CsvSource({
            "Logo bolsillo, 1, 8542.00, 11000.00, 9500.00, 9000.00, 11000.00, 11000.00, 2458.00, TRAMO_1_MINORISTA, 4",
            "Logo bolsillo, 4, 8542.00, 11000.00, 9500.00, 9000.00, 11000.00, 44000.00, 9832.00, TRAMO_1_MINORISTA, 1",
            "Logo chico, 5, 8567.00, 11000.00, 9500.00, 9000.00, 9500.00, 47500.00, 4665.00, TRAMO_2_SEMI_MAYORISTA, 5",
            "Media hoja, 9, 8710.00, 11200.00, 9700.00, 9200.00, 9700.00, 87300.00, 8910.00, TRAMO_2_SEMI_MAYORISTA, 1",
            "Hoja A4 completa, 10, 8920.00, 11500.00, 10000.00, 9500.00, 9500.00, 95000.00, 5800.00, TRAMO_3_MAYORISTA, 0",
            "Frente + espalda, 15, 11840.00, 15000.00, 13500.00, 12800.00, 12800.00, 192000.00, 14400.00, TRAMO_3_MAYORISTA, 0"
    })
    @DisplayName("CA-01 / RN-01: Aplica precios y costos exactos de la Matriz 3.4 A en los límites de tramo")
    void shouldApplyExactSublimacionTierPricesAndCosts_whenOfficialMatrixThresholdsAreEvaluated(
            String estampa,
            int cantidad,
            BigDecimal costo,
            BigDecimal p1,
            BigDecimal p2,
            BigDecimal p3,
            BigDecimal precioEsperado,
            BigDecimal subtotalEsperado,
            BigDecimal gananciaEsperada,
            TramoSublimacion tramoEsperado,
            int faltanEsperado
    ) {
        // ARRANGE
        Producto remeraSub = crearProductoPersonalizado(1, "Remera Spun Sublimable", TecnicaEstampado.SUBLIMACION);
        TarifaEstampado tarifa = crearTarifaSublimacion(10L, estampa, costo, p1, p2, p3);
        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraSub));
        when(tarifaRepository.findById(10L)).thenReturn(Optional.of(tarifa));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, 10L, null, TecnicaEstampado.SUBLIMACION, cantidad, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionCarritoPublicaResponse resumen = resultado.resumenPublico();
        CotizacionItemPublicoDto item = resumen.items().get(0);
        assertEquals(precioEsperado, item.precioUnitarioAplicado());
        assertEquals(subtotalEsperado, item.subtotal());
        assertEquals(costo, resultado.items().get(0).costoUnitarioAplicado());
        assertEquals(gananciaEsperada, resultado.gananciaEstimada());
        assertEquals(tramoEsperado, resumen.tramoSublimacionAplicado());
        assertEquals(faltanEsperado, resumen.faltanParaSiguienteTramo());
        assertTrue(item.acumulaSublimacion());
    }

    @Test
    @DisplayName("CA-01 / RN-02: Acumula Q_sub entre prendas SUBLIMACION de distintos talles, colores y estampas")
    void shouldAccumulateQSubAcrossMixedStampsColorsAndSizes_whenMultipleSublimacionItemsExist() {
        // ARRANGE
        Producto remeraBlanca = crearProductoPersonalizado(1, "Remera Spun Blanca", TecnicaEstampado.SUBLIMACION);
        Producto remeraGris = crearProductoPersonalizado(2, "Remera Spun Gris", TecnicaEstampado.SUBLIMACION);
        TarifaEstampado logoBolsillo = crearTarifaSublimacion(
                1L, "Logo bolsillo", new BigDecimal("8542.00"),
                new BigDecimal("11000.00"), new BigDecimal("9500.00"), new BigDecimal("9000.00"));
        TarifaEstampado frenteEspalda = crearTarifaSublimacion(
                5L, "Frente + espalda", new BigDecimal("11840.00"),
                new BigDecimal("15000.00"), new BigDecimal("13500.00"), new BigDecimal("12800.00"));

        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraBlanca));
        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraGris));
        when(tarifaRepository.findById(1L)).thenReturn(Optional.of(logoBolsillo));
        when(tarifaRepository.findById(5L)).thenReturn(Optional.of(frenteEspalda));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, 1L, null, TecnicaEstampado.SUBLIMACION, 2, "M", "Blanco"),
                new CotizacionItemRequest(2, 5L, null, TecnicaEstampado.SUBLIMACION, 3, "XL", "Gris")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        assertEquals(5, response.cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.TRAMO_2_SEMI_MAYORISTA, response.tramoSublimacionAplicado());
        assertEquals(5, response.faltanParaSiguienteTramo());
        assertEquals(TramoSublimacion.TRAMO_3_MAYORISTA, response.siguienteTramoSublimacion());

        CotizacionItemPublicoDto linea1 = response.items().get(0);
        CotizacionItemPublicoDto linea2 = response.items().get(1);
        assertEquals(new BigDecimal("9500.00"), linea1.precioUnitarioAplicado());
        assertEquals(new BigDecimal("3000.00"), linea1.ahorroLinea());
        assertFalse(linea1.requiereDosCaras());

        assertEquals(new BigDecimal("13500.00"), linea2.precioUnitarioAplicado());
        assertEquals(new BigDecimal("4500.00"), linea2.ahorroLinea());
        assertTrue(linea2.requiereDosCaras());

        assertEquals(new BigDecimal("59500.00"), response.total());
        assertEquals(new BigDecimal("7500.00"), response.ahorroTotalSublimacion());
        assertEquals(new BigDecimal("29750.00"), response.montoSena50());
        assertEquals(new BigDecimal("29750.00"), response.saldoRestanteConSena50());
    }

    @Test
    @DisplayName("CA-01 / RN-02: DTF, Taza y Digital Pack NO acumulan unidades para el tramo Q_sub de Sublimación")
    void shouldExcludeDtfTazaAndDigitalPackFromQSub_whenCartContainsMixedProductTypes() {
        // ARRANGE
        Producto remeraSub = crearProductoPersonalizado(1, "Remera Spun", TecnicaEstampado.SUBLIMACION);
        Producto remeraDtf = crearProductoPersonalizado(2, "Remera Algodón", TecnicaEstampado.DTF);
        Producto taza = crearProductoFijo(3, "Taza Cerámica", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("6500.00"), new BigDecimal("2900.00"));
        Producto pack = crearProductoFijo(4, "Pack Cumpleaños", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                new BigDecimal("4500.00"), BigDecimal.ZERO.setScale(2));

        TarifaEstampado hojaA4 = crearTarifaSublimacion(
                4L, "Hoja A4 completa", new BigDecimal("8920.00"),
                new BigDecimal("11500.00"), new BigDecimal("10000.00"), new BigDecimal("9500.00"));
        TarifaEstampado dtfChico = crearTarifaDtf(
                6L, "Logo chico", 12, new BigDecimal("13917.00"), new BigDecimal("17375.00"));

        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraSub));
        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraDtf));
        when(productoRepository.findById(3)).thenReturn(Optional.of(taza));
        when(productoRepository.findById(4)).thenReturn(Optional.of(pack));
        when(tarifaRepository.findById(4L)).thenReturn(Optional.of(hojaA4));
        when(tarifaRepository.findById(6L)).thenReturn(Optional.of(dtfChico));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, 4L, null, TecnicaEstampado.SUBLIMACION, 4, "L", "Blanco"),
                new CotizacionItemRequest(2, 6L, null, TecnicaEstampado.DTF, 3, "L", "Negro"),
                new CotizacionItemRequest(3, null, null, null, 5, null, null),
                new CotizacionItemRequest(4, null, null, null, 2, null, null)
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        assertEquals(14, response.cantidadTotalUnidades());
        assertEquals(4, response.cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.TRAMO_1_MINORISTA, response.tramoSublimacionAplicado());
        assertTrue(response.items().get(0).acumulaSublimacion());
        assertEquals(new BigDecimal("11500.00"), response.items().get(0).precioUnitarioAplicado());
        assertFalse(response.items().get(1).acumulaSublimacion());
        assertFalse(response.items().get(2).acumulaSublimacion());
        assertFalse(response.items().get(3).acumulaSublimacion());
        assertEquals(new BigDecimal("139625.00"), response.total());
    }

    @ParameterizedTest(name = "CA-02: DTF \"{0}\" x{1}u -> ${4} fijo (costo ${3})")
    @CsvSource({
            "Logo chico, 1, 12, 13917.00, 17375.00",
            "Logo chico, 12, 12, 13917.00, 17375.00",
            "Pecho / A4, 6, 6, 15833.00, 20250.00",
            "Grande, 4, 4, 17750.00, 23125.00",
            "Espalda, 2, 2, 23500.00, 31750.00",
            "Pedido mínimo (1 remera = 1m), 1, 1, 35000.00, 49000.00"
    })
    @DisplayName("CA-02: Aplica tarifas fijas oficiales de la Matriz 3.4 B sin descuento por volumen")
    void shouldApplyFixedDtfPricesWithoutVolumeDiscount_whenOfficialDtfRatesAreUsed(
            String estampa,
            int cantidad,
            int entranPorMetro,
            BigDecimal costo,
            BigDecimal precioFijo
    ) {
        // ARRANGE
        Producto remeraDtf = crearProductoPersonalizado(2, "Remera Algodón DTF", TecnicaEstampado.DTF);
        TarifaEstampado tarifaDtf = crearTarifaDtf(20L, estampa, entranPorMetro, costo, precioFijo);
        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraDtf));
        when(tarifaRepository.findById(20L)).thenReturn(Optional.of(tarifaDtf));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(2, 20L, null, TecnicaEstampado.DTF, cantidad, "M", "Negro")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = resultado.resumenPublico().items().get(0);
        assertEquals(precioFijo, item.precioUnitarioAplicado());
        assertFalse(item.acumulaSublimacion());
        assertEquals(0, resultado.resumenPublico().cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.NINGUNO, resultado.resumenPublico().tramoSublimacionAplicado());
        assertEquals(costo, resultado.items().get(0).costoUnitarioAplicado());
    }

    @Test
    @DisplayName("CA-02 / RN-03: Cotiza Taza bajo producción con stock insuficiente y Pack Digital con costo 0.00")
    void shouldQuoteTazaAsAvailableUnderProductionAndDigitalPackWithZeroCost_whenStockIsInsufficient() {
        // ARRANGE
        InsumoBase insumoTaza = crearInsumoBase(50L, "Taza Blanca", CategoriaInsumo.TAZA, 1, false, true);
        Producto taza = crearProductoFijo(3, "Taza Cerámica Blanca", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("6500.00"), new BigDecimal("2900.00"));
        taza.setInsumoBase(insumoTaza);

        Producto packDigital = crearProductoFijo(4, "Pack Cumpleaños Infantil", TipoProducto.DIGITAL_PACK,
                CategoriaProducto.DIGITAL, new BigDecimal("4500.00"), null);

        when(productoRepository.findById(3)).thenReturn(Optional.of(taza));
        when(productoRepository.findById(4)).thenReturn(Optional.of(packDigital));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(3, null, null, null, 3, null, null),
                new CotizacionItemRequest(4, null, null, null, 1, null, null)
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionCarritoPublicaResponse resumen = resultado.resumenPublico();
        assertTrue(resumen.items().get(0).disponibleBajoProduccion());
        assertFalse(resumen.items().get(1).disponibleBajoProduccion());
        assertEquals(BigDecimal.ZERO.setScale(2), resultado.items().get(1).costoUnitarioAplicado());
        assertEquals(new BigDecimal("24000.00"), resultado.total());
        assertEquals(new BigDecimal("8700.00"), resultado.costoTotal());
        assertEquals(new BigDecimal("15300.00"), resultado.gananciaEstimada());
        assertEquals(new BigDecimal("12000.00"), resultado.montoSena50());
        assertEquals(new BigDecimal("12000.00"), resultado.saldoRestanteConSena50());
    }

    @Test
    @DisplayName("CA-03 / RN-01: Calcula Seña 50% con redondeo HALF_UP y suma exacta al total en importes impares")
    void shouldCalculateHalfUpFiftyPercentDepositWithExactSum_whenTotalIsOddAmount() {
        // ARRANGE
        Producto remeraDtf = crearProductoPersonalizado(2, "Remera Algodón DTF", TecnicaEstampado.DTF);
        TarifaEstampado tarifaDtf = crearTarifaDtf(
                6L, "Logo chico", 12, new BigDecimal("13917.00"), new BigDecimal("17375.00"));
        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraDtf));
        when(tarifaRepository.findById(6L)).thenReturn(Optional.of(tarifaDtf));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(2, 6L, null, TecnicaEstampado.DTF, 1, "S", "Negro")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        assertEquals(new BigDecimal("17375.00"), response.total());
        assertEquals(new BigDecimal("8687.50"), response.montoSena50());
        assertEquals(new BigDecimal("8687.50"), response.saldoRestanteConSena50());
        assertEquals(response.total(), response.montoSena50().add(response.saldoRestanteConSena50()));
    }

    @ParameterizedTest(name = "CA-04: {0} responde HTTP {1}")
    @MethodSource("invalidQuoteRequestsProvider")
    @DisplayName("CA-04: Rechaza solicitudes inválidas o inconsistentes con ResponseStatusException tipada")
    void shouldRejectInvalidCartRequest_whenInputViolatesBusinessRules(
            String scenarioName,
            HttpStatus expectedStatus,
            String expectedMessage,
            CotizacionCarritoRequest request
    ) {
        // ARRANGE
        prepararEscenariosNegativos();

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> pricingEngineService.cotizarPublico(request)
        );

        assertNotNull(scenarioName);
        assertEquals(expectedStatus, exception.getStatusCode());
        assertEquals(expectedMessage, exception.getReason());
    }

    private static Stream<Arguments> invalidQuoteRequestsProvider() {
        return Stream.of(
                Arguments.of("carrito nulo", HttpStatus.BAD_REQUEST,
                        "El carrito debe contener al menos un ítem para cotizar", null),
                Arguments.of("carrito vacío", HttpStatus.BAD_REQUEST,
                        "El carrito debe contener al menos un ítem para cotizar", new CotizacionCarritoRequest(List.of())),
                Arguments.of("productoId nulo", HttpStatus.BAD_REQUEST,
                        "El identificador de producto es obligatorio",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(null, 1L, null, null, 1, null, null)))),
                Arguments.of("cantidad cero", HttpStatus.BAD_REQUEST,
                        "La cantidad de cada ítem debe ser mayor o igual a 1",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, 10L, null, TecnicaEstampado.SUBLIMACION, 0, null, null)))),
                Arguments.of("textil personalizado sin tarifa", HttpStatus.BAD_REQUEST,
                        "Los productos textiles personalizados requieren seleccionar una tarifa válida",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, null, null, TecnicaEstampado.SUBLIMACION, 1, null, null)))),
                Arguments.of("técnica incompatible con tarifa", HttpStatus.BAD_REQUEST,
                        "La técnica seleccionada no coincide con la tarifa de estampado elegida",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, 10L, null, TecnicaEstampado.DTF, 1, null, null)))),
                Arguments.of("tarifa enviada en pack digital", HttpStatus.BAD_REQUEST,
                        "Este tipo de producto no admite tarifas de estampado",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(4, 10L, null, null, 1, null, null)))),
                Arguments.of("producto inexistente", HttpStatus.NOT_FOUND,
                        "Producto no encontrado",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(999, 10L, null, null, 1, null, null)))),
                Arguments.of("tarifa inexistente", HttpStatus.NOT_FOUND,
                        "Tarifa de estampado no encontrada",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, 999L, null, TecnicaEstampado.SUBLIMACION, 1, null, null)))),
                Arguments.of("insumo base inexistente", HttpStatus.NOT_FOUND,
                        "Insumo base seleccionado no encontrado",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, 10L, 999L, TecnicaEstampado.SUBLIMACION, 1, null, null)))),
                Arguments.of("producto inactivo", HttpStatus.CONFLICT,
                        "El producto seleccionado no se encuentra disponible",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(5, null, null, null, 1, null, null)))),
                Arguments.of("tarifa inactiva", HttpStatus.CONFLICT,
                        "La tarifa de estampado seleccionada no está activa",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, 11L, null, TecnicaEstampado.SUBLIMACION, 1, null, null)))),
                Arguments.of("insumo consumible", HttpStatus.CONFLICT,
                        "El insumo base seleccionado no es una variante válida para venta",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(1, 10L, 51L, TecnicaEstampado.SUBLIMACION, 1, null, null)))),
                Arguments.of("producto fijo sin precio positivo", HttpStatus.CONFLICT,
                        "El producto no tiene un precio válido configurado",
                        new CotizacionCarritoRequest(List.of(new CotizacionItemRequest(6, null, null, null, 1, null, null))))
        );
    }

    private void prepararEscenariosNegativos() {
        Producto textilActivo = crearProductoPersonalizado(1, "Remera Spun", TecnicaEstampado.SUBLIMACION);
        Producto packActivo = crearProductoFijo(4, "Pack Digital", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                new BigDecimal("4500.00"), BigDecimal.ZERO);
        Producto productoInactivo = crearProductoFijo(5, "Producto Inactivo", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("5000.00"), BigDecimal.ZERO);
        productoInactivo.setActivo(false);

        Producto sinPrecio = crearProductoFijo(6, "Taza Sin Precio", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                BigDecimal.ZERO, BigDecimal.ZERO);
        sinPrecio.setPrecio(0.0);

        TarifaEstampado tarifaActiva = crearTarifaSublimacion(
                10L, "Logo bolsillo", new BigDecimal("8542.00"),
                new BigDecimal("11000.00"), new BigDecimal("9500.00"), new BigDecimal("9000.00"));
        TarifaEstampado tarifaInactiva = crearTarifaSublimacion(
                11L, "Vieja", new BigDecimal("8000.00"),
                new BigDecimal("10000.00"), new BigDecimal("9000.00"), new BigDecimal("8500.00"));
        tarifaInactiva.setActivo(false);

        InsumoBase consumible = crearInsumoBase(51L, "Resma A4", CategoriaInsumo.CONSUMIBLE, 10, true, true);

        when(productoRepository.findById(1)).thenReturn(Optional.of(textilActivo));
        when(productoRepository.findById(4)).thenReturn(Optional.of(packActivo));
        when(productoRepository.findById(5)).thenReturn(Optional.of(productoInactivo));
        when(productoRepository.findById(6)).thenReturn(Optional.of(sinPrecio));
        when(productoRepository.findById(999)).thenReturn(Optional.empty());

        when(tarifaRepository.findById(10L)).thenReturn(Optional.of(tarifaActiva));
        when(tarifaRepository.findById(11L)).thenReturn(Optional.of(tarifaInactiva));
        when(tarifaRepository.findById(999L)).thenReturn(Optional.empty());

        when(insumoBaseRepository.findById(51L)).thenReturn(Optional.of(consumible));
        when(insumoBaseRepository.findById(999L)).thenReturn(Optional.empty());
    }

    private Producto crearProductoPersonalizado(int id, String nombre, TecnicaEstampado tecnicaDefault) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        p.setCategoriaComercial(CategoriaProducto.TEXTIL);
        p.setTecnicaDefault(tecnicaDefault);
        p.setActivo(true);
        p.setPublicado(true);
        return p;
    }

    private Producto crearProductoFijo(
            int id,
            String nombre,
            TipoProducto tipo,
            CategoriaProducto categoria,
            BigDecimal precioFijo,
            BigDecimal costoFijo
    ) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setCategoriaComercial(categoria);
        p.setTecnicaDefault(TecnicaEstampado.NONE);
        p.setPrecioFijo(precioFijo);
        p.setCostoFijo(costoFijo);
        p.setPrecio(precioFijo != null ? precioFijo.doubleValue() : 0.0);
        p.setActivo(true);
        p.setPublicado(true);
        return p;
    }

    private TarifaEstampado crearTarifaSublimacion(
            Long id,
            String nombreEstampa,
            BigDecimal costo,
            BigDecimal p1,
            BigDecimal p2,
            BigDecimal p3
    ) {
        TarifaEstampado t = new TarifaEstampado();
        t.setId(id);
        t.setTecnica(TecnicaEstampado.SUBLIMACION);
        t.setNombreEstampa(nombreEstampa);
        t.setMedidaCm("medida");
        t.setCostoInsumoTotal(costo);
        t.setPrecioTramo1(p1);
        t.setPrecioTramo2(p2);
        t.setPrecioTramo3(p3);
        t.setActivo(true);
        return t;
    }

    private TarifaEstampado crearTarifaDtf(
            Long id,
            String nombreEstampa,
            int entranPorMetro,
            BigDecimal costo,
            BigDecimal precioFijo
    ) {
        TarifaEstampado t = new TarifaEstampado();
        t.setId(id);
        t.setTecnica(TecnicaEstampado.DTF);
        t.setNombreEstampa(nombreEstampa);
        t.setMedidaCm("medida");
        t.setEntranPorMetro(entranPorMetro);
        t.setCostoInsumoTotal(costo);
        t.setPrecioTramo1(precioFijo);
        t.setActivo(true);
        return t;
    }

    private InsumoBase crearInsumoBase(
            Long id,
            String nombre,
            CategoriaInsumo categoria,
            int stockActual,
            boolean esConsumible,
            boolean activo
    ) {
        InsumoBase insumo = new InsumoBase();
        insumo.setId(id);
        insumo.setNombre(nombre);
        insumo.setCategoria(categoria);
        insumo.setStockActual(stockActual);
        insumo.setStockMinimo(5);
        insumo.setCostoUnitario(new BigDecimal("2900.00"));
        insumo.setEsConsumible(esConsumible);
        insumo.setActivo(activo);
        return insumo;
    }
}
