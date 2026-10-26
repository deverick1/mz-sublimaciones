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
    public record Item(
            Integer productoId,
            Long varianteId,
            String color,
            String talle,
            String modelo,
            Integer cantidad,
            String notas,
            List<Unidad> unidades
    ) {
        public Item(Integer productoId, Integer cantidad, String notas) {
            this(productoId, null, null, null, null, cantidad, notas, List.of());
        }

        public Item(Integer productoId, Integer cantidad, String notas, List<Unidad> unidades) {
            this(productoId, null, null, null, null, cantidad, notas, unidades);
        }
    }

    public record Unidad(String archivoClave, String archivoNombre, String notas) {
    }
}
