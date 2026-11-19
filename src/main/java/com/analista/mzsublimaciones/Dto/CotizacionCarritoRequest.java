package com.analista.mzsublimaciones.Dto;

import java.util.List;

public record CotizacionCarritoRequest(
        List<CotizacionItemRequest> items
) {
}
