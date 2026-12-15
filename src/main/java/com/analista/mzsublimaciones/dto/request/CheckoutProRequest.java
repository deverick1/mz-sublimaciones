package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.FormaEntrega;
import com.analista.mzsublimaciones.model.TipoPago;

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
