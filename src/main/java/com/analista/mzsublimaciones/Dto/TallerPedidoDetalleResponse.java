package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TallerPedidoDetalleResponse(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        Integer clienteId,
        String clienteNombre,
        String formaEntrega,
        String direccionEntrega,
        String notas,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaEstimada,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean habilitadoParaEntrega,
        boolean requiereReposicion,
        boolean stockDescontado,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaInicioProduccion,
        List<TallerItemDetalleDto> items
) {
}
