package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.TallerPedidoController;
import com.analista.mzsublimaciones.Dto.TallerArchivoDto;
import com.analista.mzsublimaciones.Dto.TallerItemDetalleDto;
import com.analista.mzsublimaciones.Dto.TallerPedidoDetalleResponse;
import com.analista.mzsublimaciones.Dto.TallerPedidoResumenDto;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Service.TallerPedidoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit controller test suite for {@link TallerPedidoController} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01, CA-02, CA-04, CA-05 and RNF01 of [M07].
 */
class TallerPedidoControllerTest {

    @Test
    @DisplayName("CA-01: GET /api/pedidos/taller devuelve cola filtrada sin exponer costos ni ganancias")
    void shouldReturnWorkshopQueueJsonWithoutCosts_whenQueueRequested() throws Exception {
        // ARRANGE
        TallerPedidoService tallerService = mock(TallerPedidoService.class);
        TallerPedidoResumenDto resumen = new TallerPedidoResumenDto(
                600,
                "MZ-2026-600",
                CanalPedido.WEB,
                EstadoPedidoV3.CONFIRMADO,
                Pedido.FINANCIERO_SENIADO,
                "Ana Pérez",
                "retiro",
                new BigDecimal("30000.00"),
                new BigDecimal("15000.00"),
                new BigDecimal("15000.00"),
                false,
                false,
                true,
                true,
                1,
                LocalDateTime.of(2026, 11, 19, 9, 0),
                null
        );

        when(tallerService.listarColaTaller(null, true, null)).thenReturn(List.of(resumen));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TallerPedidoController(tallerService)).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pedidos/taller").param("requiereReposicion", "true"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pedidoId").value(600))
                .andExpect(jsonPath("$[0].requiereReposicion").value(true))
                .andExpect(jsonPath("$[0].habilitadoParaEntrega").value(false))
                .andExpect(content().string(not(containsString("costoTotal"))))
                .andExpect(content().string(not(containsString("gananciaEstimada"))));
    }

    @Test
    @DisplayName("CA-02 / RNF01: JSON de detalle para EMPLEADO omite costoTotal, gananciaEstimada y costoUnitarioAplicado")
    void shouldOmitCostFieldsInDetailJson_whenEmpleadoRequestsDetail() throws Exception {
        // ARRANGE
        TallerPedidoService tallerService = mock(TallerPedidoService.class);
        TallerPedidoDetalleResponse detalleSinCostos = new TallerPedidoDetalleResponse(
                600,
                "MZ-2026-600",
                CanalPedido.WEB,
                EstadoPedidoV3.CONFIRMADO,
                Pedido.FINANCIERO_SENIADO,
                10,
                "Ana Pérez",
                "retiro",
                null,
                "Urgente",
                new BigDecimal("30000.00"),
                null,
                null,
                new BigDecimal("15000.00"),
                new BigDecimal("15000.00"),
                false,
                false,
                true,
                true,
                LocalDateTime.of(2026, 11, 19, 9, 0),
                null,
                List.of(new TallerItemDetalleDto(
                        70, 10, "Remera Modal", TecnicaEstampado.SUBLIMACION, "M", "Blanco",
                        2, "Logo pecho", new BigDecimal("15000.00"), null, new BigDecimal("30000.00"),
                        false,
                        List.of(new TallerArchivoDto(
                                1L, CaraDiseno.FRENTE, "frente.png", "image/png", 120000L,
                                "private/disenos-clientes/frente.png",
                                "/api/pedidos/disenos/privado?storageKey=private%2Fdisenos-clientes%2Ffrente.png"
                        ))
                ))
        );

        when(tallerService.obtenerDetalleTaller(600, "empleado@mz.com")).thenReturn(detalleSinCostos);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TallerPedidoController(tallerService)).build();
        var auth = new UsernamePasswordAuthenticationToken("empleado@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pedidos/taller/600").principal(auth));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].archivos[0].cara").value("FRENTE"))
                .andExpect(content().string(not(containsString("costoTotal"))))
                .andExpect(content().string(not(containsString("gananciaEstimada"))))
                .andExpect(content().string(not(containsString("costoUnitarioAplicado"))));
    }

    @Test
    @DisplayName("CA-02: JSON de detalle para ADMIN incluye costoTotal, gananciaEstimada y costoUnitarioAplicado")
    void shouldIncludeCostFieldsInDetailJson_whenAdminRequestsDetail() throws Exception {
        // ARRANGE
        TallerPedidoService tallerService = mock(TallerPedidoService.class);
        TallerPedidoDetalleResponse detalleAdmin = new TallerPedidoDetalleResponse(
                600,
                "MZ-2026-600",
                CanalPedido.WEB,
                EstadoPedidoV3.CONFIRMADO,
                Pedido.FINANCIERO_SENIADO,
                10,
                "Ana Pérez",
                "retiro",
                null,
                null,
                new BigDecimal("30000.00"),
                new BigDecimal("23680.00"),
                new BigDecimal("6320.00"),
                new BigDecimal("15000.00"),
                new BigDecimal("15000.00"),
                false,
                false,
                true,
                true,
                LocalDateTime.of(2026, 11, 19, 9, 0),
                null,
                List.of(new TallerItemDetalleDto(
                        70, 10, "Remera Modal", TecnicaEstampado.SUBLIMACION, "M", "Blanco",
                        2, null, new BigDecimal("15000.00"), new BigDecimal("11840.00"), new BigDecimal("30000.00"),
                        false,
                        List.of()
                ))
        );

        when(tallerService.obtenerDetalleTaller(600, "admin@mz.com")).thenReturn(detalleAdmin);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TallerPedidoController(tallerService)).build();
        var auth = new UsernamePasswordAuthenticationToken("admin@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pedidos/taller/600").principal(auth));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.costoTotal").value(23680.00))
                .andExpect(jsonPath("$.gananciaEstimada").value(6320.00))
                .andExpect(jsonPath("$.items[0].costoUnitarioAplicado").value(11840.00));
    }

    @Test
    @DisplayName("CA-04: POST /api/pedidos/taller/{id}/estado devuelve 409 JSON si entrega tiene saldo pendiente")
    void shouldReturnConflictJsonError_whenTransitionBlockedByPendingBalance() throws Exception {
        // ARRANGE
        TallerPedidoService tallerService = mock(TallerPedidoService.class);
        when(tallerService.avanzarEstado(eq(602), any(), eq("empleado@mz.com")))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT,
                        "No se puede marcar como ENTREGADO un pedido con saldo pendiente"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TallerPedidoController(tallerService)).build();
        var auth = new UsernamePasswordAuthenticationToken("empleado@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/pedidos/taller/602/estado")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nuevoEstado\":\"ENTREGADO\"}")
        );

        // ASSERT
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("No se puede marcar como ENTREGADO un pedido con saldo pendiente"));
    }

    @Test
    @DisplayName("CA-05: POST /api/pedidos/taller/{id}/cancelar responde 200 OK con estadoV3 CANCELADO y stockDescontado=false")
    void shouldReturnCancelledOrderJson_whenCancelEndpointSucceeds() throws Exception {
        // ARRANGE
        TallerPedidoService tallerService = mock(TallerPedidoService.class);
        TallerPedidoDetalleResponse cancelado = new TallerPedidoDetalleResponse(
                603, "MZ-2026-603", CanalPedido.WEB, EstadoPedidoV3.CANCELADO, Pedido.FINANCIERO_PAGADO,
                10, "Ana Pérez", "retiro", null, null,
                new BigDecimal("40000.00"), null, null,
                new BigDecimal("40000.00"), new BigDecimal("0.00"),
                true, true, false, false,
                LocalDateTime.of(2026, 11, 19, 9, 0),
                LocalDateTime.of(2026, 11, 19, 10, 0),
                List.of()
        );

        when(tallerService.cancelarPedido(eq(603), any(), eq("empleado@mz.com"))).thenReturn(cancelado);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TallerPedidoController(tallerService)).build();
        var auth = new UsernamePasswordAuthenticationToken("empleado@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/pedidos/taller/603/cancelar")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Cliente desistió\"}")
        );

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoV3").value("CANCELADO"))
                .andExpect(jsonPath("$.stockDescontado").value(false))
                .andExpect(jsonPath("$.requiereReposicion").value(false));
    }
}
