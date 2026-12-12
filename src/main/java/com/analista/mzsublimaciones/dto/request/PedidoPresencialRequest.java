package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.FormaEntrega;
import com.analista.mzsublimaciones.model.MetodoPago;

import java.math.BigDecimal;
import java.util.List;

public record PedidoPresencialRequest(
        Integer clienteId,
        ClienteMostradorRequest clienteNuevo,
        FormaEntrega formaEntrega,
        String direccionEntrega,
        String notas,
        MetodoPago metodoPago,
        BigDecimal montoAbonado,
        String referenciaComprobante,
        List<CheckoutProItemRequest> items
) {
}
