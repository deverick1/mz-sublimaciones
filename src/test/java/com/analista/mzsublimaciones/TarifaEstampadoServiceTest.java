package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.TarifaEstampadoAdminDto;
import com.analista.mzsublimaciones.Dto.TarifaEstampadoRequest;
import com.analista.mzsublimaciones.Dto.TarifaPublicaDto;
import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    private TarifaEstampadoService tarifaService;

    @BeforeEach
    void setUp() {
        tarifaRepository = mock(TarifaEstampadoRepository.class);
        tarifaService = new TarifaEstampadoService(tarifaRepository);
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
        when(tarifaRepository.existsByTecnicaAndNombreEstampaIgnoreCase(TecnicaEstampado.SUBLIMACION, "Manga"))
                .thenReturn(false);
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
        when(tarifaRepository.existsByTecnicaAndNombreEstampaIgnoreCase(TecnicaEstampado.DTF, "Espalda XL"))
                .thenReturn(false);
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

    @ParameterizedTest(name = "CA-05: Rechaza tarifa inválida ({6})")
    @CsvSource({
            "NONE, 5000.00, 9000.00, , , , La técnica de estampado debe ser SUBLIMACION o DTF",
            "SUBLIMACION, 0.00, 11000.00, 9500.00, 9000.00, , El costo del insumo debe ser mayor a cero",
            "SUBLIMACION, 8500.00, 10000.00, 11000.00, 9000.00, , En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3",
            "SUBLIMACION, 8500.00, 11000.00, 9500.00, 9800.00, , En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3",
            "DTF, 15000.00, 20000.00, , , 0, En DTF la cantidad por metro debe ser mayor o igual a 1"
    })
    @DisplayName("CA-05 / RN-05: Rechaza tarifas con técnica NONE, costo inválido, tramos invertidos o DTF sin entranPorMetro")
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
                new BigDecimal(costo),
                new BigDecimal(t1),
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
        when(tarifaRepository.existsByTecnicaAndNombreEstampaIgnoreCase(TecnicaEstampado.SUBLIMACION, "logo chico"))
                .thenReturn(true);

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                tarifaService.crear(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Ya existe una tarifa con ese nombre para la técnica seleccionada", ex.getReason());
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
}
