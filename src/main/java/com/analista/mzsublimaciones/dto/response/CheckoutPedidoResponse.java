package com.analista.mzsublimaciones.dto.response;

public record CheckoutPedidoResponse(
        int pedidoId,
        String estado,
        int cantidadItems,
        double total
) {
}
