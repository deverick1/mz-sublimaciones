package com.analista.mzsublimaciones.dto.request;

import java.util.List;

public record CotizacionCarritoRequest(
        List<CotizacionItemRequest> items
) {
}
