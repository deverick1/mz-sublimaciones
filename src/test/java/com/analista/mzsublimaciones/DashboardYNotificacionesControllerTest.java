package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.DashboardFinancieroController;
import com.analista.mzsublimaciones.Controller.NotificacionAdminController;
import com.analista.mzsublimaciones.Dto.AlertaPedidoReposicionDto;
import com.analista.mzsublimaciones.Dto.CentroAlertasStockDto;
import com.analista.mzsublimaciones.Dto.DashboardAdminResponse;
import com.analista.mzsublimaciones.Dto.DesgloseCanalDto;
import com.analista.mzsublimaciones.Dto.DesgloseMetricaDto;
import com.analista.mzsublimaciones.Dto.NotificacionEmailDto;
import com.analista.mzsublimaciones.Dto.PedidoRentabilidadDto;
import com.analista.mzsublimaciones.Dto.ReporteGananciasResponse;
import com.analista.mzsublimaciones.Dto.ResumenFinancieroV3Dto;
import com.analista.mzsublimaciones.Dto.ResumenOperativoTallerDto;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.Service.DashboardFinancieroService;
import com.analista.mzsublimaciones.Service.NotificacionEmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit controller test suite for {@link DashboardFinancieroController} and
 * {@link NotificacionAdminController} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-02 to CA-05 of [M08].
 */
class DashboardYNotificacionesControllerTest {

    @Test
    @DisplayName("CA-04: GET /api/reportes/dashboard devuelve KPIs en BigDecimal y centro de alertas")
    void shouldReturnDashboardJsonWithKpisAndAlerts_whenGetDashboardCalled() throws Exception {
        // ARRANGE
        DashboardFinancieroService dashboardService = mock(DashboardFinancieroService.class);
        DashboardAdminResponse response = new DashboardAdminResponse(
                null,
                null,
                new ResumenFinancieroV3Dto(
                        new BigDecimal("79000.00"),
                        new BigDecimal("53000.00"),
                        new BigDecimal("26000.00"),
                        new BigDecimal("32.91"),
                        new BigDecimal("54500.00"),
                        new BigDecimal("24500.00"),
                        2
                ),
                List.of(new DesgloseMetricaDto(
                        "SUBLIMACION", 2, new BigDecimal("30000.00"), new BigDecimal("18000.00"), new BigDecimal("12000.00"))),
                List.of(new DesgloseCanalDto(
                        "WEB", 1, new BigDecimal("30000.00"), new BigDecimal("18000.00"), new BigDecimal("12000.00"))),
                Map.of("EFECTIVO", new BigDecimal("30000.00")),
                new ResumenOperativoTallerDto(Map.of("EN_PRODUCCION", 1L), 1L, 1L, 0L),
                new CentroAlertasStockDto(
                        List.of(),
                        List.of(),
                        List.of(new AlertaPedidoReposicionDto(
                                800, "MZ-WEB-800", EstadoPedidoV3.EN_PRODUCCION, "Ana Pérez",
                                LocalDateTime.of(2026, 11, 20, 9, 0)))
                )
        );
        when(dashboardService.obtenerDashboard(null, null)).thenReturn(response);

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new DashboardFinancieroController(dashboardService))
                .build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/reportes/dashboard"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.resumenFinanciero.gananciaNetaReal").value(26000.00))
                .andExpect(jsonPath("$.resumenFinanciero.margenPorcentual").value(32.91))
                .andExpect(jsonPath("$.operativo.notificacionesError").value(1))
                .andExpect(jsonPath("$.alertasStock.pedidosAProducir[0].codigo").value("MZ-WEB-800"));
    }

    @Test
    @DisplayName("CA-03: GET /api/reportes/ganancias devuelve detalle por pedido filtrado por rango de fechas")
    void shouldReturnProfitReportJson_whenGetGananciasCalledWithDateRange() throws Exception {
        // ARRANGE
        DashboardFinancieroService dashboardService = mock(DashboardFinancieroService.class);
        LocalDate desde = LocalDate.of(2026, 11, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 30);

        ReporteGananciasResponse response = new ReporteGananciasResponse(
                desde,
                hasta,
                new ResumenFinancieroV3Dto(
                        new BigDecimal("11000.00"),
                        new BigDecimal("8542.00"),
                        new BigDecimal("2458.00"),
                        new BigDecimal("22.35"),
                        new BigDecimal("11000.00"),
                        new BigDecimal("0.00"),
                        1
                ),
                List.of(),
                List.of(),
                List.of(new PedidoRentabilidadDto(
                        813, "MZ-OK-1", CanalPedido.WEB, EstadoPedidoV3.CONFIRMADO, "Juan Díaz",
                        new BigDecimal("11000.00"), new BigDecimal("8542.00"), new BigDecimal("2458.00"),
                        new BigDecimal("11000.00"), new BigDecimal("0.00"), LocalDateTime.of(2026, 11, 19, 9, 15)))
        );
        when(dashboardService.obtenerReporteGanancias(desde, hasta)).thenReturn(response);

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new DashboardFinancieroController(dashboardService))
                .build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/reportes/ganancias")
                .param("desde", "2026-11-01")
                .param("hasta", "2026-11-30"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.gananciaNetaReal").value(2458.00))
                .andExpect(jsonPath("$.pedidos[0].codigo").value("MZ-OK-1"));
    }

    @Test
    @DisplayName("CA-03: GET /api/reportes/dashboard devuelve 400 Bad Request JSON si desde es posterior a hasta")
    void shouldReturnBadRequestJson_whenDateRangeIsInvalid() throws Exception {
        // ARRANGE
        DashboardFinancieroService dashboardService = mock(DashboardFinancieroService.class);
        LocalDate desde = LocalDate.of(2026, 11, 22);
        LocalDate hasta = LocalDate.of(2026, 11, 20);
        when(dashboardService.obtenerDashboard(desde, hasta))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La fecha 'desde' no puede ser posterior a 'hasta'"));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new DashboardFinancieroController(dashboardService))
                .build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/reportes/dashboard")
                .param("desde", "2026-11-22")
                .param("hasta", "2026-11-20"));

        // ASSERT
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La fecha 'desde' no puede ser posterior a 'hasta'"));
    }

    @Test
    @DisplayName("CA-05: GET /api/reportes/alertas devuelve CentroAlertasStockDto")
    void shouldReturnUnifiedAlertsJson_whenGetAlertasCalled() throws Exception {
        // ARRANGE
        DashboardFinancieroService dashboardService = mock(DashboardFinancieroService.class);
        CentroAlertasStockDto alertas = new CentroAlertasStockDto(
                List.of(),
                List.of(),
                List.of(new AlertaPedidoReposicionDto(
                        900, "MZ-PROD-900", EstadoPedidoV3.EN_PRODUCCION, "Taller",
                        LocalDateTime.of(2026, 11, 20, 8, 0)))
        );
        when(dashboardService.obtenerCentroAlertas()).thenReturn(alertas);

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new DashboardFinancieroController(dashboardService))
                .build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/reportes/alertas"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidosAProducir[0].pedidoId").value(900));
    }

    @Test
    @DisplayName("CA-02: GET y POST de notificaciones email devuelven listado, reintento OK y 409 si ya enviado")
    void shouldListAndRetryNotificationsAndHandleConflict_whenAdminOperatesInbox() throws Exception {
        // ARRANGE
        NotificacionEmailService notificacionService = mock(NotificacionEmailService.class);
        NotificacionEmailDto errorDto = new NotificacionEmailDto(
                50L, 701, "MZ-WEB-701", "cliente@mz.com",
                TipoNotificacionEmail.PAGO_CONFIRMADO, EstadoNotificacionEmail.ERROR,
                1, "SMTP timeout", LocalDateTime.of(2026, 11, 20, 10, 0), null
        );
        NotificacionEmailDto enviadoDto = new NotificacionEmailDto(
                50L, 701, "MZ-WEB-701", "cliente@mz.com",
                TipoNotificacionEmail.PAGO_CONFIRMADO, EstadoNotificacionEmail.ENVIADO,
                2, null, LocalDateTime.of(2026, 11, 20, 10, 0), LocalDateTime.of(2026, 11, 20, 10, 5)
        );
        when(notificacionService.listarNotificaciones(EstadoNotificacionEmail.ERROR, null))
                .thenReturn(List.of(errorDto));
        when(notificacionService.reintentarNotificacion(50L)).thenReturn(enviadoDto);
        when(notificacionService.reintentarNotificacion(51L))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "La notificación ya fue enviada"));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new NotificacionAdminController(notificacionService))
                .build();

        // ACT & ASSERT
        mockMvc.perform(get("/api/admin/notificaciones-email").param("estado", "ERROR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].estado").value("ERROR"));

        mockMvc.perform(post("/api/admin/notificaciones-email/50/reintentar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENVIADO"))
                .andExpect(jsonPath("$.intentos").value(2));

        mockMvc.perform(post("/api/admin/notificaciones-email/51/reintentar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La notificación ya fue enviada"));
    }
}
