package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pedidos")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    // Opcional: si el cliente se borra, el pedido queda sin cliente en vez de romperse.
    @ManyToOne(optional = true)
    @JoinColumn(name = "cliente_id", nullable = true)
    private Cliente cliente;

    // Vínculo al catálogo de productos vendibles (Insumo), para pedidos
    // que parten de un producto/diseño ya existente en el catálogo.
    // Opcional porque el pedido puede ser un diseño 100% personalizado sin
    // producto de catálogo asociado (queda solo en "detalle" + "fotoDiseno").
    @ManyToOne(optional = true)
    @JoinColumn(name = "producto_id", nullable = true)
    private Insumo producto;

    // Texto libre para la personalización (ej: "foto mascota", "logo empresa")
    private String detalle;

    private int cantidad;

    private LocalDate fechaEntrega;

    private double monto;

    // pendiente | produccion | terminado | entregado
    private String estado;

    private boolean pagado;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String fotoDiseno;
}