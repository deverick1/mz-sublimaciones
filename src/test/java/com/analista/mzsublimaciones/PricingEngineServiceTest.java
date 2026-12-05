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
 * Business model: Prenda Base (minorista o mayorista si Q_fisico >= 10) + Adicional de Estampa fijo.
 * Los packs digitales (DIGITAL_PACK) nunca suman al conteo físico ni activan descuento mayorista.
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
    @DisplayName("Regla Componible: Con 10+ físicos combinados (básicos + personalizadas + tazas) baja SOLO la prenda base y la estampa queda fija")
    void shouldApplyWholesaleToBaseGarmentsAndKeepStampAddonFixed_whenCombinedPhysicalUnitsReachTen() {
        // ARRANGE
        Producto remeraLisa = crearProductoFijo(
                1, "Remera Básica Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), new BigDecimal("5000.00"));
        Producto remeraPers = crearProductoPersonalizado(
                2, "Remera Modal Personalizable", TecnicaEstampado.SUBLIMACION,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), new BigDecimal("5000.00"));
        Producto taza = crearProductoFijo(
                3, "Taza Cerámica", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                new BigDecimal("6500.00"), new BigDecimal("5000.00"), new BigDecimal("2900.00"));

        TarifaEstampado frenteEspalda = crearTarifaSublimacion(
                5L, "Frente + espalda", new BigDecimal("2000.00"),
                new BigDecimal("6000.00"), new BigDecimal("4500.00"), new BigDecimal("3500.00"));

        when(productoRepository.findById(1)).thenReturn(Optional.of(remeraLisa));
        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraPers));
        when(productoRepository.findById(3)).thenReturn(Optional.of(taza));
        when(tarifaRepository.findById(5L)).thenReturn(Optional.of(frenteEspalda));

        // 5 lisas + 2 personalizadas + 3 tazas = 10 unidades físicas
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
        assertEquals(TramoSublimacion.TRAMO_3_MAYORISTA, response.tramoSublimacionAplicado());

        // 5 lisas: $8.000 c/u = $40.000 (ahorro $10.000)
        CotizacionItemPublicoDto lineaLisa = response.items().get(0);
        assertEquals(new BigDecimal("10000.00"), lineaLisa.precioListaUnitario());
        assertEquals(new BigDecimal("8000.00"), lineaLisa.precioUnitarioAplicado());
        assertEquals(new BigDecimal("10000.00"), lineaLisa.ahorroLinea());
        assertEquals(new BigDecimal("40000.00"), lineaLisa.subtotal());

        // 2 personalizadas: base $8.000 + estampa fija $6.000 = $14.000 c/u (lista $16.000, ahorro $4.000)
        CotizacionItemPublicoDto lineaPers = response.items().get(1);
        assertEquals(new BigDecimal("16000.00"), lineaPers.precioListaUnitario());
        assertEquals(new BigDecimal("14000.00"), lineaPers.precioUnitarioAplicado());
        assertEquals(new BigDecimal("4000.00"), lineaPers.ahorroLinea());
        assertEquals(new BigDecimal("28000.00"), lineaPers.subtotal());
        assertTrue(lineaPers.requiereDosCaras());

        // 3 tazas: $5.000 c/u = $15.000 (ahorro $4.500)
        CotizacionItemPublicoDto lineaTaza = response.items().get(2);
        assertEquals(new BigDecimal("6500.00"), lineaTaza.precioListaUnitario());
        assertEquals(new BigDecimal("5000.00"), lineaTaza.precioUnitarioAplicado());
        assertEquals(new BigDecimal("4500.00"), lineaTaza.ahorroLinea());
        assertEquals(new BigDecimal("15000.00"), lineaTaza.subtotal());

        // Total: 40.000 + 28.000 + 15.000 = 83.000 | Ahorro total: 18.500
        assertEquals(new BigDecimal("83000.00"), response.total());
        assertEquals(new BigDecimal("18500.00"), response.ahorroTotalSublimacion());
        assertEquals(new BigDecimal("41500.00"), response.montoSena50());
        assertEquals(new BigDecimal("41500.00"), response.saldoRestanteConSena50());
    }

    @Test
    @DisplayName("Regla Anti-Abuso: 9 Packs PDF + 1 Remera suman solo 1 físico y NO activan descuento mayorista")
    void shouldNeverCountDigitalPacksTowardPhysicalWholesaleThreshold_whenCartHasNinePacksAndOneShirt() {
        // ARRANGE
        Producto pack = crearProductoFijo(
                4, "Pack Vectores PDF", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                new BigDecimal("4500.00"), new BigDecimal("3000.00"), BigDecimal.ZERO.setScale(2));
        Producto remera = crearProductoFijo(
                1, "Remera Básica Lisa", TipoProducto.FISICO_LISO, CategoriaProducto.TEXTIL,
                new BigDecimal("10000.00"), new BigDecimal("8000.00"), new BigDecimal("5000.00"));

        when(productoRepository.findById(4)).thenReturn(Optional.of(pack));
        when(productoRepository.findById(1)).thenReturn(Optional.of(remera));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(4, null, null, null, 9, null, null),
                new CotizacionItemRequest(1, null, null, TecnicaEstampado.NONE, 1, "M", "Blanco")
        ));

        // ACT
        CotizacionCarritoPublicaResponse response = pricingEngineService.cotizarPublico(request);

        // ASSERT
        assertEquals(10, response.cantidadTotalUnidades());
        assertEquals(1, response.cantidadSublimacionTotal());
        assertEquals(TramoSublimacion.TRAMO_1_MINORISTA, response.tramoSublimacionAplicado());
        assertFalse(response.items().get(0).acumulaSublimacion());
        assertTrue(response.items().get(1).acumulaSublimacion());
        // Pack sigue a $4.500 y la única remera sigue a $10.000 (NO $8.000)
        assertEquals(new BigDecimal("4500.00"), response.items().get(0).precioUnitarioAplicado());
        assertEquals(new BigDecimal("10000.00"), response.items().get(1).precioUnitarioAplicado());
        assertEquals(new BigDecimal("0.00"), response.ahorroTotalSublimacion());
        assertEquals(new BigDecimal("50500.00"), response.total());
    }

    @Test
    @DisplayName("DTF: En 10+ físicos baja la prenda base y el adicional DTF permanece fijo")
    void shouldLowerBasePriceAndKeepDtfServiceFixed_whenDtfGarmentsReachTenPhysicalUnits() {
        // ARRANGE
        Producto remeraDtf = crearProductoPersonalizado(
                2, "Remera Algodón DTF", TecnicaEstampado.DTF,
                new BigDecimal("12000.00"), new BigDecimal("9500.00"), new BigDecimal("6000.00"));
        TarifaEstampado tarifaDtf = crearTarifaDtf(
                20L, "Pecho / A4", 6, new BigDecimal("3500.00"), new BigDecimal("7000.00"));

        when(productoRepository.findById(2)).thenReturn(Optional.of(remeraDtf));
        when(tarifaRepository.findById(20L)).thenReturn(Optional.of(tarifaDtf));

        CotizacionCarritoRequest request = new CotizacionCarritoRequest(List.of(
                new CotizacionItemRequest(2, 20L, null, TecnicaEstampado.DTF, 10, "M", "Negro")
        ));

        // ACT
        CotizacionCarritoInterna resultado = pricingEngineService.cotizarInterno(request);

        // ASSERT
        CotizacionItemPublicoDto item = resultado.resumenPublico().items().get(0);
        // Base mayorista $9.500 + adicional DTF fijo $7.000 = $16.500 (lista $19.000, ahorro $25.000)
        assertEquals(new BigDecimal("19000.00"), item.precioListaUnitario());
        assertEquals(new BigDecimal("16500.00"), item.precioUnitarioAplicado());
        assertEquals(new BigDecimal("25000.00"), item.ahorroLinea());
        assertEquals(new BigDecimal("165000.00"), item.subtotal());
        assertEquals(new BigDecimal("9500.00"), resultado.items().get(0).costoUnitarioAplicado());
        assertTrue(item.acumulaSublimacion());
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
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        p.setCategoriaComercial(CategoriaProducto.TEXTIL);
        p.setTecnicaDefault(tecnicaDefault);
        p.setPrecioFijo(precioBase);
        p.setPrecio(precioBase != null ? precioBase.doubleValue() : 0.0);
        p.setPrecioMayorista(precioMayorista != null ? precioMayorista.doubleValue() : null);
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
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setCategoriaComercial(categoria);
        p.setTecnicaDefault(TecnicaEstampado.NONE);
        p.setPrecioFijo(precioFijo);
        p.setPrecio(precioFijo != null ? precioFijo.doubleValue() : 0.0);
        p.setPrecioMayorista(precioMayorista != null ? precioMayorista.doubleValue() : null);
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
}
