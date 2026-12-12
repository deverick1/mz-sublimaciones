package com.analista.mzsublimaciones.dto.response;

import java.util.List;

public record CentroAlertasStockDto(
        List<InsumoBaseResponse> insumosStockNegativo,
        List<InsumoBaseResponse> insumosBajoMinimo,
        List<AlertaPedidoReposicionDto> pedidosAProducir
) {
}
