package com.analista.mzsublimaciones.Dto;

import java.util.List;

public record AlertasStockResponse(
        List<InsumoBaseResponse> requierenReposicion,
        List<InsumoBaseResponse> bajoMinimo
) {
}
