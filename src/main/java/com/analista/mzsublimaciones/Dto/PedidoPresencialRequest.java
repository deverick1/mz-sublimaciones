package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.FormaEntrega;
import com.analista.mzsublimaciones.Model.MetodoPago;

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
