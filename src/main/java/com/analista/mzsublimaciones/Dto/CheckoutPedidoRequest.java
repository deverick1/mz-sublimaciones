package com.analista.mzsublimaciones.Dto;

import java.util.List;

public record CheckoutPedidoRequest(
        String nombre,
        String telefono,
        String email,
        String formaEntrega,
        String direccionEntrega,
        String notas,
        List<Item> items
) {
    public record Item(Integer productoId, Integer cantidad, String notas, List<Unidad> unidades) {
        public Item(Integer productoId, Integer cantidad, String notas) {
            this(productoId, cantidad, notas, List.of());
        }
    }

    public record Unidad(String archivoClave, String archivoNombre, String notas) {
    }
}
