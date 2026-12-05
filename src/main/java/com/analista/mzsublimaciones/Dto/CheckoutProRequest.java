package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.FormaEntrega;
import com.analista.mzsublimaciones.Model.TipoPago;

import java.util.List;

public record CheckoutProRequest(
        TipoPago tipoPago,
        FormaEntrega formaEntrega,
        String direccionEntrega,
        String notas,
        List<CheckoutProItemRequest> items,
        String mobileReturnUrl
) {
    public CheckoutProRequest(
            TipoPago tipoPago,
            FormaEntrega formaEntrega,
            String direccionEntrega,
            String notas,
            List<CheckoutProItemRequest> items
    ) {
        this(tipoPago, formaEntrega, direccionEntrega, notas, items, null);
    }
}
