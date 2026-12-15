package com.analista.mzsublimaciones.dto.response;

public record CheckoutPagoResponse(
        int pedidoId,
        String estado,
        int cantidadItems,
        double total,
        double montoACobrar,
        String metodoPago,
        String initPoint,
        String instruccionesTransferencia
) {
    public CheckoutPagoResponse(
            int pedidoId,
            String estado,
            int cantidadItems,
            double total,
            String initPoint
    ) {
        this(pedidoId, estado, cantidadItems, total, total, "mercadopago", initPoint, null);
    }
}

