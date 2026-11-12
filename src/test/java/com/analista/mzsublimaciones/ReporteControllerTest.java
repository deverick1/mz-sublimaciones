package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.ReporteController;
import com.analista.mzsublimaciones.Dto.ReporteFinancieroDto;
import com.analista.mzsublimaciones.Service.ReporteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link ReporteController} following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-04 of [FIN-02].
 */
class ReporteControllerTest {

    private ReporteService reporteService;
    private ReporteController controller;

    @BeforeEach
    void setUp() {
        reporteService = mock(ReporteService.class);
        controller = new ReporteController(reporteService);
    }

    @Test
    @DisplayName("CA-04: Retorna HTTP 200 OK con el ReporteFinancieroDto generado por ReporteService")
    void shouldReturnOkWithFinancialReport_whenObtenerReporteFinancieroCalled() {
        // ARRANGE
        ReporteFinancieroDto expectedDto = new ReporteFinancieroDto(
                13000.0,
                5000.0,
                5000.0,
                18000.0,
                Map.of("Mercado Pago", 5000.0, "Transferencia", 8000.0),
                List.of(),
                List.of(),
                List.of()
        );
        when(reporteService.generarReporteFinanciero()).thenReturn(expectedDto);

        // ACT
        ResponseEntity<ReporteFinancieroDto> response = controller.obtenerReporteFinanciero();

        // ASSERT
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(13000.0, response.getBody().totalIngresos());
        assertEquals(5000.0, response.getBody().totalSenias());
        verify(reporteService).generarReporteFinanciero();
    }
}
