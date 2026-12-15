package com.analista.mzsublimaciones.dto.response;

import java.util.List;

public record AlertasStockResponse(
        List<InsumoBaseResponse> requierenReposicion,
        List<InsumoBaseResponse> bajoMinimo
) {
}
