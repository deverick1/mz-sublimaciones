package com.analista.mzsublimaciones.dto.request;

import java.util.List;

public record CheckoutPedidoRequest(
        String nombre,
        String telefono,
        String email,
        String formaEntrega,
        String direccionEntrega,
        String notas,
        String metodoPago,
        String tipoCobro,
        List<Item> items
) {
    public CheckoutPedidoRequest(
            String nombre,
            String telefono,
            String email,
            String formaEntrega,
            String direccionEntrega,
            String notas,
            List<Item> items
    ) {
        this(nombre, telefono, email, formaEntrega, direccionEntrega, notas, "mercadopago", "total", items);
    }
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

        public Item(Integer productoId, Integer cantidad, String talle, String color, String notas, List<Unidad> unidades) {
            this(productoId, null, color, talle, null, cantidad, notas, unidades);
        }
    }

    public record Unidad(
            String archivoClave,
            String archivoNombre,
            String notas,
            List<Diseno> disenos
    ) {
        public Unidad(String archivoClave, String archivoNombre, String notas) {
            this(archivoClave, archivoNombre, notas, List.of());
        }
    }

    public record Diseno(
            String archivoClave,
            String archivoNombre,
            String notas,
            String previewStorageKey
    ) {
        public Diseno(String archivoClave, String archivoNombre, String notas) {
            this(archivoClave, archivoNombre, notas, null);
        }
    }
}
