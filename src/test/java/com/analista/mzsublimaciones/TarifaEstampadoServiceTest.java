package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.TarifaBajadaPlanchaDto;
import com.analista.mzsublimaciones.Dto.TarifaBajadaPlanchaRequest;
import com.analista.mzsublimaciones.Dto.TarifaEstampadoAdminDto;
import com.analista.mzsublimaciones.Dto.TarifaEstampadoRequest;
import com.analista.mzsublimaciones.Dto.TarifaPublicaDto;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.ConfiguracionTarifaEstampado;
import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Repository.ConfiguracionTarifaEstampadoRepository;
import com.analista.mzsublimaciones.Repository.TarifaEstampadoRepository;
import com.analista.mzsublimaciones.Service.TarifaEstampadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link TarifaEstampadoService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01, CA-05 and Business Rules RN-01, RN-05, RN-06 of [M02].
 */
class TarifaEstampadoServiceTest {

    private TarifaEstampadoRepository tarifaRepository;
    private ConfiguracionTarifaEstampadoRepository configTarifaRepository;
    private TarifaEstampadoService tarifaService;

    @BeforeEach
    void setUp() {
        tarifaRepository = mock(TarifaEstampadoRepository.class);
        configTarifaRepository = mock(ConfiguracionTarifaEstampadoRepository.class);
        tarifaService = new TarifaEstampadoService(tarifaRepository, configTarifaRepository);
    }

    @Test
    @DisplayName("CA-05 / RN-01 / RN-05: Crea tarifa SUBLIMACION con tramos decrecientes en BigDecimal")
    void shouldCreateSublimacionRate_whenTiersAreDescendingAndValid() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.SUBLIMACION,
                "Manga",
                "12 x 12",
                null,
                new BigDecimal("8800.00"),
                new BigDecimal("11800.00"),
                new BigDecimal("10200.00"),
                new BigDecimal("9600.00"),
                true
        );
        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.SUBLIMACION, CategoriaProducto.TEXTIL, "Manga"))
                .thenReturn(Optional.empty());
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> {
            TarifaEstampado saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.crear(request);

        // ASSERT
        assertNotNull(result);
        assertEquals(11L, result.id());
        assertEquals(TecnicaEstampado.SUBLIMACION, result.tecnica());
        assertEquals("Manga", result.nombreEstampa());
        assertEquals(new BigDecimal("8800.00"), result.costoInsumoTotal());
        assertEquals(new BigDecimal("11800.00"), result.precioTramo1());
        assertEquals(new BigDecimal("10200.00"), result.precioTramo2());
        assertEquals(new BigDecimal("9600.00"), result.precioTramo3());
        assertTrue(result.activo());
    }

    @Test
    @DisplayName("CA-05 / RN-01: Crea tarifa DTF válida con entranPorMetro >= 1")
    void shouldCreateDtfRate_whenEntranPorMetroAndPriceAreValid() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.DTF,
                "Espalda XL",
                "45 x 55",
                2,
                new BigDecimal("24000.00"),
                new BigDecimal("32500.00"),
                null,
                null,
                true
        );
        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.DTF, CategoriaProducto.TEXTIL, "Espalda XL"))
                .thenReturn(Optional.empty());
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> {
            TarifaEstampado saved = invocation.getArgument(0);
            saved.setId(12L);
            return saved;
        });

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.crear(request);

        // ASSERT
        assertNotNull(result);
        assertEquals(12L, result.id());
        assertEquals(TecnicaEstampado.DTF, result.tecnica());
        assertEquals(2, result.entranPorMetro());
        assertEquals(new BigDecimal("32500.00"), result.precioTramo1());
    }

    @Test
    @DisplayName("Formulario simplificado: Crea tarifa SUBLIMACION solo con Técnica, Medida, Nombre y Precio")
    void shouldCreateSimplifiedSublimacionRate_whenOnlyFourFieldsAreProvided() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.SUBLIMACION,
                "Hoja A4",
                "21 x 29.7",
                null,
                null,
                new BigDecimal("12500.00"),
                null,
                null,
                true
        );
        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.SUBLIMACION, CategoriaProducto.TEXTIL, "Hoja A4"))
                .thenReturn(Optional.empty());
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> {
            TarifaEstampado saved = invocation.getArgument(0);
            saved.setId(15L);
            return saved;
        });

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.crear(request);

        // ASSERT
        assertNotNull(result);
        assertEquals(15L, result.id());
        assertEquals(TecnicaEstampado.SUBLIMACION, result.tecnica());
        assertEquals("Hoja A4", result.nombreEstampa());
        assertEquals("21 x 29.7", result.medidaCm());
        assertEquals(new BigDecimal("0.00"), result.costoInsumoTotal());
        assertEquals(new BigDecimal("12500.00"), result.precioTramo1());
        assertNull(result.precioTramo2());
        assertNull(result.precioTramo3());
        assertNull(result.entranPorMetro());
        assertTrue(result.activo());
    }

    @Test
    @DisplayName("Formulario simplificado: Crea tarifa DTF solo con Técnica, Medida, Nombre y Precio (entranPorMetro default = 1)")
    void shouldCreateSimplifiedDtfRate_whenOnlyFourFieldsAreProvided() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.DTF,
                "Frente A4 DTF",
                "21 x 29.7",
                null,
                null,
                new BigDecimal("16000.00"),
                null,
                null,
                true
        );
        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.DTF, CategoriaProducto.TEXTIL, "Frente A4 DTF"))
                .thenReturn(Optional.empty());
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> {
            TarifaEstampado saved = invocation.getArgument(0);
            saved.setId(16L);
            return saved;
        });

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.crear(request);

        // ASSERT
        assertNotNull(result);
        assertEquals(16L, result.id());
        assertEquals(TecnicaEstampado.DTF, result.tecnica());
        assertEquals(1, result.entranPorMetro());
        assertEquals(new BigDecimal("0.00"), result.costoInsumoTotal());
        assertEquals(new BigDecimal("16000.00"), result.precioTramo1());
    }

    @Test
    @DisplayName("Formulario simplificado: Al actualizar tarifa DTF con 4 campos preserva costoInsumoTotal y entranPorMetro existentes")
    void shouldPreserveExistingInternalFields_whenUpdatingWithSimplifiedFourFieldRequest() {
        // ARRANGE
        TarifaEstampado existente = new TarifaEstampado();
        existente.setId(20L);
        existente.setTecnica(TecnicaEstampado.DTF);
        existente.setNombreEstampa("A3");
        existente.setMedidaCm("28 x 35");
        existente.setEntranPorMetro(5);
        existente.setCostoInsumoTotal(new BigDecimal("4600.00"));
        existente.setPrecioTramo1(new BigDecimal("18000.00"));
        existente.setActivo(true);

        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.DTF,
                "A3 Premium",
                "29 x 38",
                null,
                null,
                new BigDecimal("21500.00"),
                null,
                null,
                true
        );

        when(tarifaRepository.findById(20L)).thenReturn(Optional.of(existente));
        when(tarifaRepository.existsByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCaseAndIdNot(
                TecnicaEstampado.DTF, CategoriaProducto.TEXTIL, "A3 Premium", 20L))
                .thenReturn(false);
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.actualizar(20L, request);

        // ASSERT
        assertEquals("A3 Premium", result.nombreEstampa());
        assertEquals("29 x 38", result.medidaCm());
        assertEquals(new BigDecimal("21500.00"), result.precioTramo1());
        assertEquals(new BigDecimal("4600.00"), result.costoInsumoTotal());
        assertEquals(5, result.entranPorMetro());
    }

    @ParameterizedTest(name = "CA-05: Rechaza tarifa inválida ({6})")
    @CsvSource({
            "NONE, 5000.00, 9000.00, , , , La técnica de estampado debe ser SUBLIMACION o DTF",
            "SUBLIMACION, -10.00, 11000.00, , , , El costo del insumo no puede ser negativo",
            "SUBLIMACION, , 0.00, , , , El precio de la estampa debe ser mayor a cero",
            "DTF, , 0.00, , , , El precio de la estampa debe ser mayor a cero",
            "SUBLIMACION, 8500.00, 10000.00, 11000.00, 9000.00, , En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3",
            "SUBLIMACION, 8500.00, 11000.00, 9500.00, 9800.00, , En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3",
            "DTF, 15000.00, 20000.00, , , 0, En DTF la cantidad por metro debe ser mayor o igual a 1"
    })
    @DisplayName("CA-05 / RN-05: Rechaza tarifas con técnica NONE, costo negativo, precio inválido, tramos invertidos o DTF entranPorMetro < 1")
    void shouldRejectRateWithBadRequest_whenValidationFails(
            String tecnica,
            String costo,
            String t1,
            String t2,
            String t3,
            Integer entranPorMetro,
            String expectedMessage
    ) {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.valueOf(tecnica),
                "Estampa Test",
                "10 x 10",
                entranPorMetro,
                costo == null ? null : new BigDecimal(costo),
                t1 == null ? null : new BigDecimal(t1),
                t2 == null ? null : new BigDecimal(t2),
                t3 == null ? null : new BigDecimal(t3),
                true
        );

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                tarifaService.crear(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verify(tarifaRepository, never()).save(any(TarifaEstampado.class));
    }

    @Test
    @DisplayName("CA-05: Rechaza con 409 CONFLICT tarifa duplicada para la misma técnica y nombre")
    void shouldRejectDuplicateRateWithConflict_whenTechniqueAndNameExist() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.SUBLIMACION,
                "logo chico",
                "10 x 10",
                null,
                new BigDecimal("8567.00"),
                new BigDecimal("11000.00"),
                new BigDecimal("9500.00"),
                new BigDecimal("9000.00"),
                true
        );
        TarifaEstampado existenteActiva = new TarifaEstampado();
        existenteActiva.setId(99L);
        existenteActiva.setTecnica(TecnicaEstampado.SUBLIMACION);
        existenteActiva.setCategoriaProducto(CategoriaProducto.TEXTIL);
        existenteActiva.setNombreEstampa("Logo chico");
        existenteActiva.setActivo(true);
        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.SUBLIMACION, CategoriaProducto.TEXTIL, "logo chico"))
                .thenReturn(Optional.of(existenteActiva));

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                tarifaService.crear(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Ya existe una tarifa con ese nombre para la categoría y técnica seleccionadas", ex.getReason());
        verify(tarifaRepository, never()).save(any(TarifaEstampado.class));
    }

    @Test
    @DisplayName("CA-05 / RN-06: Lista tarifas públicas por técnica sin exponer costo interno")
    void shouldReturnPublicRatesWithoutCost_whenFilteredByTechnique() {
        // ARRANGE
        TarifaEstampado logoBolsillo = new TarifaEstampado();
        logoBolsillo.setId(1L);
        logoBolsillo.setTecnica(TecnicaEstampado.SUBLIMACION);
        logoBolsillo.setNombreEstampa("Logo bolsillo");
        logoBolsillo.setMedidaCm("8 x 8");
        logoBolsillo.setCostoInsumoTotal(new BigDecimal("8542.00"));
        logoBolsillo.setPrecioTramo1(new BigDecimal("11000.00"));
        logoBolsillo.setPrecioTramo2(new BigDecimal("9500.00"));
        logoBolsillo.setPrecioTramo3(new BigDecimal("9000.00"));
        logoBolsillo.setActivo(true);

        when(tarifaRepository.findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado.SUBLIMACION))
                .thenReturn(List.of(logoBolsillo));

        // ACT
        List<TarifaPublicaDto> result = tarifaService.listarPublicas(TecnicaEstampado.SUBLIMACION);

        // ASSERT
        assertEquals(1, result.size());
        assertEquals("Logo bolsillo", result.get(0).nombreEstampa());
        assertEquals(new BigDecimal("11000.00"), result.get(0).precioTramo1());
        assertEquals(new BigDecimal("9500.00"), result.get(0).precioTramo2());
        assertEquals(new BigDecimal("9000.00"), result.get(0).precioTramo3());
    }

    @Test
    @DisplayName("Bajada de plancha global: devuelve $2.500 por defecto y permite actualizar a un valor válido")
    void shouldReturnDefaultAndPersistUpdatedGlobalBajadaPlancha_whenValidAmountProvided() {
        // ARRANGE
        when(configTarifaRepository.findById(ConfiguracionTarifaEstampado.CONFIG_ID)).thenReturn(Optional.empty());
        when(configTarifaRepository.save(any(ConfiguracionTarifaEstampado.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        TarifaBajadaPlanchaDto initial = tarifaService.obtenerPrecioBajadaPlancha();
        TarifaBajadaPlanchaDto updated = tarifaService.actualizarPrecioBajadaPlancha(
                new TarifaBajadaPlanchaRequest(new BigDecimal("3150.5"))
        );

        // ASSERT
        assertEquals(new BigDecimal("2500.00"), initial.precioBajadaPlancha());
        assertEquals(new BigDecimal("3150.50"), updated.precioBajadaPlancha());
        verify(configTarifaRepository).save(any(ConfiguracionTarifaEstampado.class));
    }

    @Test
    @DisplayName("Bajada de plancha global: rechaza con 400 valores nulos, negativos o excesivos")
    void shouldRejectInvalidGlobalBajadaPlancha_whenNullNegativeOrTooLarge() {
        // ARRANGE
        TarifaBajadaPlanchaRequest nullReq = new TarifaBajadaPlanchaRequest(null);
        TarifaBajadaPlanchaRequest negReq = new TarifaBajadaPlanchaRequest(new BigDecimal("-1.00"));
        TarifaBajadaPlanchaRequest hugeReq = new TarifaBajadaPlanchaRequest(new BigDecimal("10000001.00"));

        // ACT & ASSERT
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> tarifaService.actualizarPrecioBajadaPlancha(nullReq)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> tarifaService.actualizarPrecioBajadaPlancha(negReq)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> tarifaService.actualizarPrecioBajadaPlancha(hugeReq)).getStatusCode());
        verify(configTarifaRepository, never()).save(any(ConfiguracionTarifaEstampado.class));
    }

    @Test
    @DisplayName("Tarifa TAZA: permite crear tarifa SUBLIMACION para categoría TAZA")
    void shouldCreateTazaSublimacionRate_whenCategoryIsTazaAndTechniqueIsSublimacion() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.SUBLIMACION,
                CategoriaProducto.TAZA,
                "Envolvente",
                "20 x 9.5",
                null,
                new BigDecimal("1500.00"),
                new BigDecimal("11000.00"),
                null,
                null,
                true
        );
        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.SUBLIMACION, CategoriaProducto.TAZA, "Envolvente"))
                .thenReturn(Optional.empty());
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> {
            TarifaEstampado saved = invocation.getArgument(0);
            saved.setId(31L);
            return saved;
        });

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.crear(request);

        // ASSERT
        assertNotNull(result);
        assertEquals(31L, result.id());
        assertEquals(CategoriaProducto.TAZA, result.categoriaProducto());
        assertEquals(TecnicaEstampado.SUBLIMACION, result.tecnica());
        assertEquals("Envolvente", result.nombreEstampa());
    }

    @Test
    @DisplayName("Tarifa TAZA: rechaza con 400 DTF para categoría TAZA al crear y actualizar")
    void shouldRejectDtfRateForTaza_whenCreatingOrUpdating() {
        // ARRANGE
        TarifaEstampadoRequest createDtfTaza = new TarifaEstampadoRequest(
                TecnicaEstampado.DTF,
                CategoriaProducto.TAZA,
                "Frente taza DTF",
                "10 x 9",
                null,
                null,
                new BigDecimal("9000.00"),
                null,
                null,
                true
        );
        TarifaEstampado existente = new TarifaEstampado();
        existente.setId(44L);
        existente.setTecnica(TecnicaEstampado.SUBLIMACION);
        existente.setCategoriaProducto(CategoriaProducto.TAZA);
        when(tarifaRepository.findById(44L)).thenReturn(Optional.of(existente));

        // ACT & ASSERT
        ResponseStatusException createEx = assertThrows(ResponseStatusException.class, () ->
                tarifaService.crear(createDtfTaza));
        ResponseStatusException updateEx = assertThrows(ResponseStatusException.class, () ->
                tarifaService.actualizar(44L, createDtfTaza));

        assertEquals(HttpStatus.BAD_REQUEST, createEx.getStatusCode());
        assertEquals("Las tarifas para tazas solo pueden usar Sublimación", createEx.getReason());
        assertEquals(HttpStatus.BAD_REQUEST, updateEx.getStatusCode());
        assertEquals("Las tarifas para tazas solo pueden usar Sublimación", updateEx.getReason());
        verify(tarifaRepository, never()).save(any(TarifaEstampado.class));
    }

    @Test
    @DisplayName("Tarifa categoría inválida: rechaza con 400 categoría DIGITAL")
    void shouldRejectDigitalCategoryRate_whenCreatingTarifa() {
        // ARRANGE
        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.SUBLIMACION,
                CategoriaProducto.DIGITAL,
                "Pack",
                "A4",
                null,
                null,
                new BigDecimal("5000.00"),
                null,
                null,
                true
        );

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                tarifaService.crear(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("La categoría de la tarifa debe ser TEXTIL o TAZA", ex.getReason());
    }

    @Test
    @DisplayName("Tarifas públicas: filtra por categoriaProducto y oculta tarifas DTF de TAZA")
    void shouldFilterPublicRatesByCategoryAndHideInvalidTazaDtf_whenCategoriaProductoProvided() {
        // ARRANGE
        TarifaEstampado tazaSub = new TarifaEstampado();
        tazaSub.setId(50L);
        tazaSub.setTecnica(TecnicaEstampado.SUBLIMACION);
        tazaSub.setCategoriaProducto(CategoriaProducto.TAZA);
        tazaSub.setNombreEstampa("Envolvente");
        tazaSub.setMedidaCm("20 x 9.5");
        tazaSub.setPrecioTramo1(new BigDecimal("11000.00"));
        tazaSub.setActivo(true);

        TarifaEstampado tazaDtfInvalida = new TarifaEstampado();
        tazaDtfInvalida.setId(51L);
        tazaDtfInvalida.setTecnica(TecnicaEstampado.DTF);
        tazaDtfInvalida.setCategoriaProducto(CategoriaProducto.TAZA);
        tazaDtfInvalida.setNombreEstampa("Legada DTF");
        tazaDtfInvalida.setMedidaCm("10 x 10");
        tazaDtfInvalida.setPrecioTramo1(new BigDecimal("9000.00"));
        tazaDtfInvalida.setActivo(true);

        when(tarifaRepository.findByActivoTrueOrderByTecnicaAscIdAsc())
                .thenReturn(List.of(tazaSub, tazaDtfInvalida));

        // ACT
        List<TarifaPublicaDto> result = tarifaService.listarPublicas(null, CategoriaProducto.TAZA);

        // ASSERT
        assertEquals(1, result.size());
        assertEquals(50L, result.get(0).id());
        assertEquals(CategoriaProducto.TAZA, result.get(0).categoriaProducto());
        assertEquals(TecnicaEstampado.SUBLIMACION, result.get(0).tecnica());
    }

    @Test
    @DisplayName("Eliminación lógica: desactiva tarifa existente y persiste activo = false")
    void shouldDeactivateTarifa_whenIdExists() {
        // ARRANGE
        TarifaEstampado tarifa = new TarifaEstampado();
        tarifa.setId(25L);
        tarifa.setNombreEstampa("Hoja A4");
        tarifa.setActivo(true);
        when(tarifaRepository.findById(25L)).thenReturn(Optional.of(tarifa));

        // ACT
        tarifaService.desactivar(25L);

        // ASSERT
        assertFalse(tarifa.isActivo());
        verify(tarifaRepository).save(tarifa);
    }

    @Test
    @DisplayName("Eliminación lógica: lanza 404 NOT_FOUND cuando la tarifa no existe")
    void shouldThrowNotFound_whenDeactivatingNonExistentTarifa() {
        // ARRANGE
        when(tarifaRepository.findById(999L)).thenReturn(Optional.empty());

        // ACT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                tarifaService.desactivar(999L));

        // ASSERT
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(tarifaRepository, never()).save(any(TarifaEstampado.class));
    }

    @Test
    @DisplayName("Reactivación tras soft-delete: reutiliza registro inactivo con igual técnica, categoría y nombre reiniciando internos")
    void shouldReactivateDeletedTarifa_whenCreatingWithSameTechniqueCategoryAndName() {
        // ARRANGE
        TarifaEstampado inactivaDtf = new TarifaEstampado();
        inactivaDtf.setId(77L);
        inactivaDtf.setTecnica(TecnicaEstampado.DTF);
        inactivaDtf.setCategoriaProducto(CategoriaProducto.TEXTIL);
        inactivaDtf.setNombreEstampa("Espalda Reutilizable");
        inactivaDtf.setMedidaCm("30 x 40");
        inactivaDtf.setCostoInsumoTotal(new BigDecimal("4500.00"));
        inactivaDtf.setEntranPorMetro(4);
        inactivaDtf.setPrecioTramo1(new BigDecimal("18000.00"));
        inactivaDtf.setActivo(false);

        TarifaEstampadoRequest request = new TarifaEstampadoRequest(
                TecnicaEstampado.DTF,
                CategoriaProducto.TEXTIL,
                "Espalda Reutilizable",
                "32 x 42",
                null,
                null,
                new BigDecimal("21000.00"),
                null,
                null,
                true
        );

        when(tarifaRepository.findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
                TecnicaEstampado.DTF, CategoriaProducto.TEXTIL, "Espalda Reutilizable"))
                .thenReturn(Optional.of(inactivaDtf));
        when(tarifaRepository.save(any(TarifaEstampado.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        TarifaEstampadoAdminDto result = tarifaService.crear(request);

        // ASSERT
        assertNotNull(result);
        assertEquals(77L, result.id());
        assertTrue(result.activo());
        assertEquals("32 x 42", result.medidaCm());
        assertEquals(new BigDecimal("21000.00"), result.precioTramo1());
        assertEquals(new BigDecimal("0.00"), result.costoInsumoTotal());
        assertEquals(1, result.entranPorMetro());
        verify(tarifaRepository).save(inactivaDtf);
    }
}
