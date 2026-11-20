package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.CajaSaldoController;
import com.analista.mzsublimaciones.Controller.MostradorPedidoController;
import com.analista.mzsublimaciones.Dto.CobroSaldoResponse;
import com.analista.mzsublimaciones.Dto.PagoCajaItemDto;
import com.analista.mzsublimaciones.Dto.PedidoOperativoItemDto;
import com.analista.mzsublimaciones.Dto.PedidoOperativoResponse;
import com.analista.mzsublimaciones.Dto.ResumenCajaPedidoResponse;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.MetodoPago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Service.CajaSaldoService;
import com.analista.mzsublimaciones.Service.PedidoPresencialService;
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
 * Unit controller test suite for {@link MostradorPedidoController} and {@link CajaSaldoController}
 * following ATDD and AAA pattern. Covers CA-01, CA-04, CA-05, CA-07 and RNF01 of [M06].
 */
class MostradorYCajaControllerTest {

    @Test
    @DisplayName("CA-04 / RNF01: JSON de alta presencial para EMPLEADO omite costoTotal, gananciaEstimada y costoUnitarioAplicado")
    void shouldOmitCostAndProfitFieldsFromJson_whenEmpleadoCreatesPresencialOrder() throws Exception {
        // ARRANGE
        PedidoPresencialService presencialService = mock(PedidoPresencialService.class);
        PedidoOperativoResponse dtoSinCostos = new PedidoOperativoResponse(
                402,
                "MZ-2026-402",
                CanalPedido.PRESENCIAL,
                EstadoPedidoV3.CONFIRMADO,
                Pedido.FINANCIERO_SENIADO,
                15,
                "Carlos Vera",
                new BigDecimal("40000.00"),
                null,
                null,
                new BigDecimal("20000.00"),
                new BigDecimal("20000.00"),
                false,
                true,
                true,
                2L,
                List.of(new PedidoOperativoItemDto(
                        1, 10, "Remera Modal", TecnicaEstampado.SUBLIMACION, "M", "Blanco",
                        4, new BigDecimal("10000.00"), null, new BigDecimal("40000.00"), false
                ))
        );

        when(presencialService.registrarPedidoPresencial(any(), eq("empleado@mz.com"))).thenReturn(dtoSinCostos);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MostradorPedidoController(presencialService)).build();
        var auth = new UsernamePasswordAuthenticationToken("empleado@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/pedidos/presencial")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":15,\"metodoPago\":\"EFECTIVO\",\"montoAbonado\":20000}")
        );

        // ASSERT
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.pedidoId").value(402))
                .andExpect(jsonPath("$.estadoV3").value("CONFIRMADO"))
                .andExpect(jsonPath("$.total").value(40000.00))
                .andExpect(content().string(not(containsString("costoTotal"))))
                .andExpect(content().string(not(containsString("gananciaEstimada"))))
                .andExpect(content().string(not(containsString("costoUnitarioAplicado"))));
    }

    @Test
    @DisplayName("CA-04: JSON de alta presencial para ADMIN incluye costoTotal, gananciaEstimada y costoUnitarioAplicado")
    void shouldIncludeCostAndProfitFieldsInJson_whenAdminCreatesPresencialOrder() throws Exception {
        // ARRANGE
        PedidoPresencialService presencialService = mock(PedidoPresencialService.class);
        PedidoOperativoResponse dtoConCostos = new PedidoOperativoResponse(
                401,
                "MZ-2026-401",
                CanalPedido.PRESENCIAL,
                EstadoPedidoV3.CONFIRMADO,
                Pedido.FINANCIERO_SENIADO,
                55,
                "Lucía Gómez",
                new BigDecimal("30000.00"),
                new BigDecimal("18000.00"),
                new BigDecimal("12000.00"),
                new BigDecimal("15000.00"),
                new BigDecimal("15000.00"),
                false,
                false,
                true,
                1L,
                List.of(new PedidoOperativoItemDto(
                        1, 10, "Remera Modal", TecnicaEstampado.SUBLIMACION, "M", "Blanco",
                        2, new BigDecimal("15000.00"), new BigDecimal("9000.00"), new BigDecimal("30000.00"), false
                ))
        );

        when(presencialService.registrarPedidoPresencial(any(), eq("admin@mz.com"))).thenReturn(dtoConCostos);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MostradorPedidoController(presencialService)).build();
        var auth = new UsernamePasswordAuthenticationToken("admin@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/pedidos/presencial")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":55,\"metodoPago\":\"EFECTIVO\",\"montoAbonado\":15000}")
        );

        // ASSERT
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.costoTotal").value(18000.00))
                .andExpect(jsonPath("$.gananciaEstimada").value(12000.00))
                .andExpect(jsonPath("$.items[0].costoUnitarioAplicado").value(9000.00));
    }

    @Test
    @DisplayName("CA-05/CA-06: POST /api/pagos/caja/saldo devuelve 200 OK con desbloqueo y habilitación de entrega")
    void shouldReturnUpdatedBalanceJson_whenCobroSaldoSucceeds() throws Exception {
        // ARRANGE
        CajaSaldoService cajaService = mock(CajaSaldoService.class);
        CobroSaldoResponse dto = new CobroSaldoResponse(
                901,
                300,
                "MZ-2026-300",
                EstadoPedidoV3.PAGADO_DISPONIBLE,
                Pedido.FINANCIERO_PAGADO,
                new BigDecimal("10000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("0.00"),
                true,
                true,
                true,
                MetodoPago.EFECTIVO,
                TipoPago.SALDO_RESTANTE,
                5L,
                "Cajero Local",
                null,
                LocalDateTime.of(2026, 11, 19, 15, 0)
        );

        when(cajaService.registrarCobroSaldo(any(), eq("cajero@mz.com"))).thenReturn(dto);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CajaSaldoController(cajaService)).build();
        var auth = new UsernamePasswordAuthenticationToken("cajero@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/pagos/caja/saldo")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pedidoId\":300,\"monto\":5000,\"metodo\":\"EFECTIVO\"}")
        );

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.pagoId").value(901))
                .andExpect(jsonPath("$.pagado").value(true))
                .andExpect(jsonPath("$.descargasHabilitadas").value(true))
                .andExpect(jsonPath("$.habilitadoParaEntrega").value(true));
    }

    @Test
    @DisplayName("CA-05: POST /api/pagos/caja/saldo propaga 409 CONFLICT en JSON cuando el pedido ya está saldado")
    void shouldReturnConflictErrorJson_whenCajaOrderAlreadyPaid() throws Exception {
        // ARRANGE
        CajaSaldoService cajaService = mock(CajaSaldoService.class);
        when(cajaService.registrarCobroSaldo(any(), eq("cajero@mz.com")))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "El pedido ya se encuentra saldado al 100%"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CajaSaldoController(cajaService)).build();
        var auth = new UsernamePasswordAuthenticationToken("cajero@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(
                post("/api/pagos/caja/saldo")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pedidoId\":502,\"monto\":1000,\"metodo\":\"EFECTIVO\"}")
        );

        // ASSERT
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El pedido ya se encuentra saldado al 100%"));
    }

    @Test
    @DisplayName("CA-07: GET /api/pagos/caja/pedido/{id} devuelve resumen de caja sin costos internos")
    void shouldReturnResumenCajaJsonWithoutInternalCosts_whenResumenRequested() throws Exception {
        // ARRANGE
        CajaSaldoService cajaService = mock(CajaSaldoService.class);
        ResumenCajaPedidoResponse resumen = new ResumenCajaPedidoResponse(
                300,
                "MZ-2026-300",
                EstadoPedidoV3.SENADO,
                Pedido.FINANCIERO_SENIADO,
                new BigDecimal("10000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("5000.00"),
                false,
                false,
                List.of(new PagoCajaItemDto(
                        801,
                        new BigDecimal("5000.00"),
                        "EFECTIVO",
                        TipoPago.SENA_50,
                        "Mostrador",
                        null,
                        2L,
                        LocalDateTime.of(2026, 11, 19, 10, 30)
                ))
        );

        when(cajaService.obtenerResumenCajaPedido(300)).thenReturn(resumen);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CajaSaldoController(cajaService)).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pagos/caja/pedido/300"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidoId").value(300))
                .andExpect(jsonPath("$.saldoPendiente").value(5000.00))
                .andExpect(jsonPath("$.pagos[0].canalRecepcion").value("Mostrador"))
                .andExpect(content().string(not(containsString("costoTotal"))))
                .andExpect(content().string(not(containsString("gananciaEstimada"))));
    }
}
