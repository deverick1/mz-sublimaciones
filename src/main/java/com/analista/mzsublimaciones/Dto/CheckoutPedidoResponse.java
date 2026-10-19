package com.analista.mzsublimaciones.Dto;

public record CheckoutPedidoResponse(
        int pedidoId,
        String estado,
        int cantidadItems,
        double total
) {
}
