package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.dto.request.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.dto.request.CotizacionItemRequest;
import com.analista.mzsublimaciones.model.CategoriaInsumo;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.InsumoBase;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TarifaEstampado;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.model.TramoSublimacion;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.TarifaEstampadoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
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
 * Business model: Prenda Base (minorista o mayorista si Q_producto >= cantidadMinimaMayorista del producto)
 * + Adicional de Estampa fijo. Productos distintos NO suman entre sí y los packs digitales (DIGITAL_PACK)
 * nunca activan descuento mayorista.
 */
class PricingEngineServiceTest {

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
        when(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha()).thenReturn(BigDecimal.ZERO);
        pricingEngineService = new PricingEngineService(
                productoRepository,
                tarifaRepository,
                insumoBaseRepository,
                tarifaEstampadoService
        );
    }

    @Test
    @DisplayName("Regla Componible: Debajo de 10 físicos cobra prenda base minorista + adicional de estampa fijo")
    void shouldChargeRetailBasePlusFixedStampAddon_whenPhysicalUnitsAreBelowTen() {
        // ARRANGE
        Producto remeraSub = crearProductoPersonalizado(
                1, "Remera Spun Sublimable", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), new BigDecimal("5000.00"));
        TarifaEstampado tarifaA4 = crearTarifaSublimacion(
                10L, "Hoja A4 completa", new BigDecimal("1200.00"),
                new BigDecimal("5000.00"), new BigDecimal("4000.00"), new BigDecimal("3500.00"));

        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraSub));
        when(tarifaRepository.findById(10L)).thenReturn(Optional.of(tarifaA4));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, 10L, null, TecnicaEstampado.SUBLIMACION, 6, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionCarritoPublicaResponse resumen = resultado.resumenPublico();
        CotizacionItemPublicoDto item = resumen.items().get(0);
        // 6 < 10 -> prenda minorista $10.000 + adicional estampa fijo $5.000 = $15.000 (sin descuento por 5-9)
        assertEquals(new BigDecimal("15000.00"), item.precioListaUnitario());
        assertEquals(new BigDecimal("15000.00"), item.precioUnitarioAplicado());
        assertEquals(new BigDecimal("0.00"), item.ahorroLinea());
        assertEquals(new BigDecimal("90000.00"), item.subtotal());
        assertEquals(new BigDecimal("6200.00"), resultado.items().get(0).costoUnitarioAplicado());
        assertEquals(new BigDecimal("52800.00"), resultado.gananciaEstimada());
        assertEquals(6, resumen.cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.TRAMO_1_MINORISTA, resumen.tramoSublimacionAplicado());
        assertTrue(item.acumulaSublimacion());
    }

    @Test
    @DisplayName("Regla Individual: Productos distintos que suman 10 físicos NO activan mayorista si ninguno alcanza su mínimo")
    void shouldNotApplyWholesale_whenCombinedDistinctProductsReachTenWithoutMeetingIndividualMinimums() {
        // ARRANGE
        Producto remeraLisa = crearProductoFijo(
                1, "Remera Básica Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), 10, new BigDecimal("5000.00"));
        Producto remeraPers = crearProductoPersonalizado(
                2, "Remera Modal Personalizable", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), 10, new BigDecimal("5000.00"));
        Producto taza = crearProductoFijo(
                3, "Taza Cerámica", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("6500.00"), new BigDecimal("5000.00"), 10, new BigDecimal("2900.00"));

        TarifaEstampado frenteEspalda = crearTarifaSublimacion(
                5L, "Frente + espalda", new BigDecimal("2000.00"),
                new BigDecimal("6000.00"), new BigDecimal("4500.00"), new BigDecimal("3500.00"));

        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraLisa));
        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraPers));
        when(productoRepository.findById(3)).thenReturn(Optional.of(taza));
        when(tarifaRepository.findById(5L)).thenReturn(Optional.of(frenteEspalda));

        // 5 lisas + 2 personalizadas + 3 tazas = 10 unidades físicas combinadas, pero ninguna llega a 10
        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, null, null, TecnicaEstampado.NONE, 5, "M", "Blanco"),
                new CotizacionItemRequest(2, 5L, null, TecnicaEstampado.SUBLIMACION, 2, "L", "Blanco"),
                new CotizacionItemRequest(3, null, null, null, 3, null, null)
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionCarritoPublicaResponse response = resultado.resumenPublico();
        assertEquals(10, response.cantidadTotalUnidades());
        assertEquals(10, response.cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.TRAMO_1_MINORISTA, response.tramoSublimacionAplicado());
        assertEquals(new BigDecimal("0.00"), response.ahorroTotalSublimacion());

        CotizacionItemPublicoDto lineaLisa = response.items().get(0);
        assertEquals(new BigDecimal("10000.00"), lineaLisa.precioUnitarioAplicado());
        assertFalse(lineaLisa.mayoristaAplicado());
        assertEquals(10, lineaLisa.cantidadMinimaMayorista());
        assertEquals(5, lineaLisa.faltanParaMayorista());
        assertEquals(new BigDecimal("8000.00"), lineaLisa.precioMayoristaBase());

        CotizacionItemPublicoDto lineaPers = response.items().get(1);
        assertEquals(new BigDecimal("16000.00"), lineaPers.precioUnitarioAplicado());
        assertFalse(lineaPers.mayoristaAplicado());
        assertEquals(10, lineaPers.cantidadMinimaMayorista());
        assertEquals(8, lineaPers.faltanParaMayorista());
        assertEquals(new BigDecimal("8000.00"), lineaPers.precioMayoristaBase());
        assertTrue(lineaPers.requiereDosCaras());

        CotizacionItemPublicoDto lineaTaza = response.items().get(2);
        assertEquals(new BigDecimal("6500.00"), lineaTaza.precioUnitarioAplicado());
        assertFalse(lineaTaza.mayoristaAplicado());
        assertEquals(10, lineaTaza.cantidadMinimaMayorista());
        assertEquals(7, lineaTaza.faltanParaMayorista());
        assertEquals(new BigDecimal("5000.00"), lineaTaza.precioMayoristaBase());

        // Total: 5*10.000 + 2*16.000 + 3*6.500 = 50.000 + 32.000 + 19.500 = 101.500
        assertEquals(new BigDecimal("101500.00"), response.total());
    }

    @Test
    @DisplayName("Regla Individual: Un producto con mínimo 6 aplica mayorista desde 6 mientras otro con mínimo 10 sigue minorista")
    void shouldApplyWholesaleIndependentlyPerProduct_whenOneProductMeetsCustomMinimumBelowTenAndAnotherDoesNot() {
        // ARRANGE
        Producto taza = crearProductoFijo(
                3, "Taza Cerámica", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("6500.00"), new BigDecimal("5000.00"), 6, new BigDecimal("2900.00"));
        Producto remera = crearProductoFijo(
                1, "Remera Básica Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), 10, new BigDecimal("5000.00"));

        when(productoRepository.findById(3)).thenReturn(Optional.of(taza));
        when(productoRepository.findById(1)).thenReturn(Optional.of(remera));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(3, null, null, null, 6, null, null),
                new CotizacionItemRequest(1, null, null, TecnicaEstampado.NONE, 4, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionCarritoPublicaResponse response = resultado.resumenPublico();
        assertEquals(TramoSublimacion.TRAMO_3_MAYORISTA, response.tramoSublimacionAplicado());

        CotizacionItemPublicoDto lineaTaza = response.items().get(0);
        assertEquals(new BigDecimal("5000.00"), lineaTaza.precioUnitarioAplicado());
        assertTrue(lineaTaza.mayoristaAplicado());
        assertEquals(0, lineaTaza.faltanParaMayorista());
        assertEquals(new BigDecimal("9000.00"), lineaTaza.ahorroLinea());
        assertEquals(new BigDecimal("30000.00"), lineaTaza.subtotal());

        CotizacionItemPublicoDto lineaRemera = response.items().get(1);
        assertEquals(new BigDecimal("10000.00"), lineaRemera.precioUnitarioAplicado());
        assertFalse(lineaRemera.mayoristaAplicado());
        assertEquals(6, lineaRemera.faltanParaMayorista());
        assertEquals(new BigDecimal("0.00"), lineaRemera.ahorroLinea());
        assertEquals(new BigDecimal("40000.00"), lineaRemera.subtotal());

        assertEquals(new BigDecimal("70000.00"), response.total());
        assertEquals(new BigDecimal("9000.00"), response.ahorroTotalSublimacion());
    }

    @Test
    @DisplayName("Regla Individual: Acumula unidades del mismo producto aunque varíen talle, color o estampa")
    void shouldAccumulateSameProductAcrossDifferentSizesColorsAndStamps_whenCombinedUnitsMeetProductMinimum() {
        // ARRANGE
        Producto remeraPers = crearProductoPersonalizado(
                1, "Remera Spun Sublimable", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), 5, new BigDecimal("5000.00"));
        TarifaEstampado tarifaA4 = crearTarifaSublimacion(
                10L, "Hoja A4 completa", new BigDecimal("1200.00"),
                new BigDecimal("5000.00"), new BigDecimal("4000.00"), new BigDecimal("3500.00"));
        TarifaEstampado frenteEspalda = crearTarifaSublimacion(
                11L, "Frente + espalda", new BigDecimal("2000.00"),
                new BigDecimal("6000.00"), new BigDecimal("4500.00"), new BigDecimal("3500.00"));

        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraPers));
        when(tarifaRepository.findById(10L)).thenReturn(Optional.of(tarifaA4));
        when(tarifaRepository.findById(11L)).thenReturn(Optional.of(frenteEspalda));

        // 3 (M, Blanco, A4) + 2 (L, Negro, Frente+Espalda) del MISMO producto id=1 -> total producto = 5 >= 5
        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(1, 10L, null, TecnicaEstampado.SUBLIMACION, 3, "M", "Blanco"),
                new CotizacionItemRequest(1, 11L, null, TecnicaEstampado.SUBLIMACION, 2, "L", "Negro")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionCarritoPublicaResponse response = resultado.resumenPublico();
        CotizacionItemPublicoDto linea1 = response.items().get(0);
        CotizacionItemPublicoDto linea2 = response.items().get(1);

        assertEquals(5, linea1.cantidadAcumuladaProducto());
        assertTrue(linea1.mayoristaAplicado());
        assertEquals(new BigDecimal("13000.00"), linea1.precioUnitarioAplicado());
        assertEquals(new BigDecimal("39000.00"), linea1.subtotal());

        assertEquals(5, linea2.cantidadAcumuladaProducto());
        assertTrue(linea2.mayoristaAplicado());
        assertEquals(new BigDecimal("14000.00"), linea2.precioUnitarioAplicado());
        assertEquals(new BigDecimal("28000.00"), linea2.subtotal());

        assertEquals(new BigDecimal("10000.00"), response.ahorroTotalSublimacion());
        assertEquals(new BigDecimal("67000.00"), response.total());
    }

    @Test
    @DisplayName("Regla Individual: Con mínimo personalizado > 10 (ej: 15), 10 unidades siguen a precio minorista")
    void shouldStayRetail_whenProductHasCustomMinimumAboveTenAndCartHasTenUnits() {
        // ARRANGE
        Producto buzo = crearProductoFijo(
                7, "Buzo Friza Premium", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("20000.00"), new BigDecimal("16000.00"), 15, new BigDecimal("10000.00"));
        when(productoRepository.findById(7)).thenReturn(Optional.of(buzo));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(7, null, null, TecnicaEstampado.NONE, 10, "L", "Negro")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        CotizacionItemPublicoDto item = response.items().get(0);
        assertFalse(item.mayoristaAplicado());
        assertEquals(5, item.faltanParaMayorista());
        assertEquals(new BigDecimal("20000.00"), item.precioUnitarioAplicado());
        assertEquals(new BigDecimal("0.00"), response.ahorroTotalSublimacion());
        assertEquals(new BigDecimal("200000.00"), response.total());
    }

    @Test
    @DisplayName("Regla Individual: Productos sin precio mayorista o con mayorista >= lista mantienen precio minorista y metadata nula")
    void shouldNotApplyWholesaleAndExposeNullMetadata_whenProductHasNoWholesaleOrWholesaleIsNotLowerThanRetail() {
        // ARRANGE
        Producto sinMayorista = crearProductoFijo(
                8, "Gorra Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("8000.00"), null, null, new BigDecimal("3500.00"));
        Producto mayoristaInvalido = crearProductoFijo(
                9, "Chomba Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("10000.00"), new BigDecimal("12000.00"), 5, new BigDecimal("5000.00"));

        when(productoRepository.findById(8)).thenReturn(Optional.of(sinMayorista));
        when(productoRepository.findById(9)).thenReturn(Optional.of(mayoristaInvalido));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(8, null, null, TecnicaEstampado.NONE, 20, null, "Negro"),
                new CotizacionItemRequest(9, null, null, TecnicaEstampado.NONE, 20, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        CotizacionItemPublicoDto itemSin = response.items().get(0);
        assertFalse(itemSin.mayoristaAplicado());
        assertEquals(null, itemSin.cantidadMinimaMayorista());
        assertEquals(0, itemSin.faltanParaMayorista());
        assertEquals(null, itemSin.precioMayoristaBase());
        assertEquals(new BigDecimal("8000.00"), itemSin.precioUnitarioAplicado());

        CotizacionItemPublicoDto itemInv = response.items().get(1);
        assertFalse(itemInv.mayoristaAplicado());
        assertEquals(null, itemInv.cantidadMinimaMayorista());
        assertEquals(0, itemInv.faltanParaMayorista());
        assertEquals(null, itemInv.precioMayoristaBase());
        assertEquals(new BigDecimal("10000.00"), itemInv.precioUnitarioAplicado());

        assertEquals(new BigDecimal("0.00"), response.ahorroTotalSublimacion());
    }

    @Test
    @DisplayName("Regla Anti-Abuso: 10 Packs PDF + 1 Remera mantienen ambos minorista aunque el pack tenga mayorista configurado")
    void shouldNeverApplyWholesaleToDigitalPacks_evenWhenPackHasWholesaleConfiguredAndMeetsMinimum() {
        // ARRANGE
        Producto pack = crearProductoFijo(
                4, "Pack Vectores PDF", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                new BigDecimal("4500.00"), new BigDecimal("3000.00"), 5, BigDecimal.ZERO.setScale(2));
        Producto remera = crearProductoFijo(
                1, "Remera Básica Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), 5, new BigDecimal("5000.00"));

        when(productoRepository.findById(4)).thenReturn(Optional.of(pack));
        when(productoRepository.findById(1)).thenReturn(Optional.of(remera));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(4, null, null, null, 10, null, null),
                new CotizacionItemRequest(1, null, null, TecnicaEstampado.NONE, 1, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        assertEquals(11, response.cantidadTotalUnidades());
        assertEquals(1, response.cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.TRAMO_1_MINORISTA, response.tramoSublimacionAplicado());
        assertFalse(response.items().get(0).acumulaSublimacion());
        assertFalse(response.items().get(0).mayoristaAplicado());
        assertEquals(null, response.items().get(0).cantidadMinimaMayorista());
        assertTrue(response.items().get(1).acumulaSublimacion());
        assertFalse(response.items().get(1).mayoristaAplicado());
        assertEquals(new BigDecimal("4500.00"), response.items().get(0).precioUnitarioAplicado());
        assertEquals(new BigDecimal("10000.00"), response.items().get(1).precioUnitarioAplicado());
        assertEquals(new BigDecimal("0.00"), response.ahorroTotalSublimacion());
        assertEquals(new BigDecimal("55000.00"), response.total());
    }

    @Test
    @DisplayName("DTF: Al alcanzar el mínimo individual del producto baja SOLO la prenda base y el adicional DTF queda fijo")
    void shouldLowerBasePriceAndKeepDtfServiceFixed_whenDtfProductReachesItsOwnMinimum() {
        // ARRANGE
        Producto remeraDtf = crearProductoPersonalizado(
                2, "Remera Algodón DTF", TecnicaEstampado.DTF,
                new BigDecimal("12000.00"), new BigDecimal("9500.00"), 6, new BigDecimal("6000.00"));
        TarifaEstampado tarifaDtf = crearTarifaDtf(
                20L, "Pecho / A4", 6, new BigDecimal("3500.00"), new BigDecimal("7000.00"));

        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraDtf));
        when(tarifaRepository.findById(20L)).thenReturn(Optional.of(tarifaDtf));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(2, 20L, null, TecnicaEstampado.DTF, 6, "M", "Negro")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = resultado.resumenPublico().items().get(0);
        // Base mayorista $9.500 + adicional DTF fijo $7.000 = $16.500 (lista $19.000, ahorro $15.000)
        assertEquals(new BigDecimal("19000.00"), item.precioListaUnitario());
        assertEquals(new BigDecimal("16500.00"), item.precioUnitarioAplicado());
        assertEquals(new BigDecimal("15000.00"), item.ahorroLinea());
        assertEquals(new BigDecimal("99000.00"), item.subtotal());
        assertEquals(new BigDecimal("9500.00"), resultado.items().get(0).costoUnitarioAplicado());
        assertTrue(item.acumulaSublimacion());
        assertTrue(item.mayoristaAplicado());
        assertEquals(6, item.cantidadMinimaMayorista());
    }

    @Test
    @DisplayName("CA-02 / RN-03: Cotiza Taza bajo producción con stock insuficiente y Pack Digital con costo 0.00")
    void shouldQuoteTazaAsAvailableUnderProductionAndDigitalPackWithZeroCost_whenStockIsInsufficient() {
        // ARRANGE
        InsumoBase insumoTaza = crearInsumoBase(50L, "Taza Blanca", CategoriaInsumo.TAZA, 1, false, true);
        Producto taza = crearProductoFijo(3, "Taza Cerámica Blanca", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("6500.00"), null, new BigDecimal("2900.00"));
        taza.setInsumoBase(insumoTaza);

        Producto packDigital = crearProductoFijo(4, "Pack Cumpleaños Infantil", TipoProducto.DIGITAL_PACK,
                CategoriaProducto.DIGITAL, new BigDecimal("4500.00"), null, null);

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
        Producto remeraDtf = crearProductoPersonalizado(
                2, "Remera Algodón DTF", TecnicaEstampado.DTF,
                new BigDecimal("10000.00"), null, new BigDecimal("5000.00"));
        TarifaEstampado tarifaDtf = crearTarifaDtf(
                6L, "Logo chico", 12, new BigDecimal("2000.00"), new BigDecimal("7375.00"));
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
                        "Los productos personalizados requieren seleccionar una tarifa válida",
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
        Producto textilActivo = crearProductoPersonalizado(
                1, "Remera Spun", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), new BigDecimal("5000.00"));
        Producto packActivo = crearProductoFijo(4, "Pack Digital", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                new BigDecimal("4500.00"), null, BigDecimal.ZERO);
        Producto productoInactivo = crearProductoFijo(5, "Producto Inactivo", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("5000.00"), null, BigDecimal.ZERO);
        productoInactivo.setActivo(false);

        Producto sinPrecio = crearProductoFijo(6, "Taza Sin Precio", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                BigDecimal.ZERO, null, BigDecimal.ZERO);
        sinPrecio.setPrecio(0.0);

        TarifaEstampado tarifaActiva = crearTarifaSublimacion(
                10L, "Logo bolsillo", new BigDecimal("1500.00"),
                new BigDecimal("3500.00"), new BigDecimal("3500.00"), new BigDecimal("3500.00"));
        TarifaEstampado tarifaInactiva = crearTarifaSublimacion(
                11L, "Vieja", new BigDecimal("1500.00"),
                new BigDecimal("3500.00"), new BigDecimal("3500.00"), new BigDecimal("3500.00"));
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

    private Producto crearProductoPersonalizado(
            int id,
            String nombre,
            TecnicaEstampado tecnicaDefault,
            BigDecimal precioBase,
            BigDecimal precioMayorista,
            BigDecimal costoBase
    ) {
        return crearProductoPersonalizado(id, nombre, tecnicaDefault, precioBase, precioMayorista, 10, costoBase);
    }

    private Producto crearProductoPersonalizado(
            int id,
            String nombre,
            TecnicaEstampado tecnicaDefault,
            BigDecimal precioBase,
            BigDecimal precioMayorista,
            Integer cantidadMinimaMayorista,
            BigDecimal costoBase
    ) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        p.setCategoriaComercial(CategoriaProducto.TEXTIL);
        p.setTecnicaDefault(tecnicaDefault);
        p.setPrecioFijo(precioBase);
        p.setPrecio(precioBase != null ? precioBase.doubleValue() : 0.0);
        p.setPrecioMayorista(precioMayorista != null ? precioMayorista.doubleValue() : null);
        p.setCantidadMinimaMayorista(cantidadMinimaMayorista);
        p.setCostoFijo(costoBase);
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
            BigDecimal precioMayorista,
            BigDecimal costoFijo
    ) {
        return crearProductoFijo(id, nombre, tipo, categoria, precioFijo, precioMayorista, 10, costoFijo);
    }

    private Producto crearProductoFijo(
            int id,
            String nombre,
            TipoProducto tipo,
            CategoriaProducto categoria,
            BigDecimal precioFijo,
            BigDecimal precioMayorista,
            Integer cantidadMinimaMayorista,
            BigDecimal costoFijo
    ) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setCategoriaComercial(categoria);
        p.setTecnicaDefault(TecnicaEstampado.NONE);
        p.setPrecioFijo(precioFijo);
        p.setPrecio(precioFijo != null ? precioFijo.doubleValue() : 0.0);
        p.setPrecioMayorista(precioMayorista != null ? precioMayorista.doubleValue() : null);
        p.setCantidadMinimaMayorista(cantidadMinimaMayorista);
        p.setCostoFijo(costoFijo);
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

    @Test
    @DisplayName("Taza personalizada: cotiza con técnica SUBLIMACION y tarifa de categoría TAZA")
    void shouldQuotePersonalizedTazaWithSublimacionTazaRate_whenValidRequestProvided() {
        // ARRANGE
        Producto taza = crearProductoPersonalizado(
                70, "Taza Cerámica", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("5000.00"), new BigDecimal("4000.00"), 6, new BigDecimal("2200.00"));
        taza.setCategoriaComercial(CategoriaProducto.TAZA);
        taza.setTaza(true);

        TarifaEstampado tarifaTaza = crearTarifaSublimacion(
                71L, "Envolvente", new BigDecimal("1200.00"),
                new BigDecimal("11000.00"), null, null);
        tarifaTaza.setCategoriaProducto(CategoriaProducto.TAZA);

        when(productoRepository.findById(70)).thenReturn(Optional.of(taza));
        when(tarifaRepository.findById(71L)).thenReturn(Optional.of(tarifaTaza));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(70, 71L, null, TecnicaEstampado.SUBLIMACION, 2, null, "Cerámica Blanca")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        assertEquals(new BigDecimal("32000.00"), response.total());
        assertEquals(TecnicaEstampado.SUBLIMACION, response.items().get(0).tecnicaAplicada());
        assertEquals(new BigDecimal("16000.00"), response.items().get(0).precioUnitarioAplicado());
    }

    @Test
    @DisplayName("Taza sin DTF: rechaza cotización de taza con técnica DTF o tarifa de categoría distinta")
    void shouldRejectDtfOnTazaAndCategoryMismatch_whenPricingPersonalizedProducts() {
        // ARRANGE
        Producto taza = crearProductoPersonalizado(
                70, "Taza Cerámica", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("5000.00"), null, 10, new BigDecimal("2200.00"));
        taza.setCategoriaComercial(CategoriaProducto.TAZA);
        taza.setTaza(true);

        Producto textil = crearProductoPersonalizado(
                72, "Remera Spun", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("10000.00"), null, 10, new BigDecimal("5000.00"));

        TarifaEstampado tarifaTextil = crearTarifaSublimacion(
                73L, "Logo bolsillo", new BigDecimal("1500.00"),
                new BigDecimal("11000.00"), null, null);
        tarifaTextil.setCategoriaProducto(CategoriaProducto.TEXTIL);

        TarifaEstampado tarifaTaza = crearTarifaSublimacion(
                74L, "Envolvente", new BigDecimal("1200.00"),
                new BigDecimal("11000.00"), null, null);
        tarifaTaza.setCategoriaProducto(CategoriaProducto.TAZA);

        when(productoRepository.findById(70)).thenReturn(Optional.of(taza));
        when(productoRepository.findById(72)).thenReturn(Optional.of(textil));
        when(tarifaRepository.findById(73L)).thenReturn(Optional.of(tarifaTextil));
        when(tarifaRepository.findById(74L)).thenReturn(Optional.of(tarifaTaza));

        CotizacionCarritoRequest reqDtfEnTaza = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(70, 74L, null, TecnicaEstampado.DTF, 1, null, null)
        ));
        CotizacionCarritoRequest reqTarifaTextilEnTaza = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(70, 73L, null, TecnicaEstampado.SUBLIMACION, 1, null, null)
        ));
        CotizacionCarritoRequest reqTarifaTazaEnTextil = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(72, 74L, null, TecnicaEstampado.SUBLIMACION, 1, null, null)
        ));

        // ACT & ASSERT
        ResponseStatusException dtfEx = assertThrows(ResponseStatusException.class, () ->
                pricingEngineService.cotizarPublico(reqDtfEnTaza));
        ResponseStatusException mismatchTazaEx = assertThrows(ResponseStatusException.class, () ->
                pricingEngineService.cotizarPublico(reqTarifaTextilEnTaza));
        ResponseStatusException mismatchTextilEx = assertThrows(ResponseStatusException.class, () ->
                pricingEngineService.cotizarPublico(reqTarifaTazaEnTextil));

        assertEquals(HttpStatus.BAD_REQUEST, dtfEx.getStatusCode());
        assertEquals("Las tazas solo admiten la técnica Sublimación", dtfEx.getReason());
        assertEquals(HttpStatus.BAD_REQUEST, mismatchTazaEx.getStatusCode());
        assertEquals("La categoría de la tarifa no coincide con la del producto seleccionado", mismatchTazaEx.getReason());
        assertEquals(HttpStatus.BAD_REQUEST, mismatchTextilEx.getStatusCode());
        assertEquals("La categoría de la tarifa no coincide con la del producto seleccionado", mismatchTextilEx.getReason());
    }
}
