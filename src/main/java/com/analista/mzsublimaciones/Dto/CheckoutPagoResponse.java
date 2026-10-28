package com.analista.mzsublimaciones.Dto;




public record CheckoutPagoResponse(
        int pedidoId,
        String estado,
        int cantidadItems,
        double total,
        String initPoint
) {
}
