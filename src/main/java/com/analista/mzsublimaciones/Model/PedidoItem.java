package com.analista.mzsublimaciones.Model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "pedido_items")
@Getter
@Setter
@NoArgsConstructor
public class PedidoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(nullable = false)
    private int productoId;

    @Column(nullable = false)
    private String nombreProducto;

    @Column(nullable = false)
    private double precioUnitario;

    @Column(nullable = false)
    private int cantidad;

    @Column(length = 1000)
    private String notas;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variante_id", nullable = true)
    private ProductoVariante variante;

    @Column(length = 100)
    private String color;

    @Column(length = 50)
    private String talle;

    @Column(length = 100)
    private String modelo;

    @Column(name = "descarga_habilitada", nullable = false)
    private boolean descargaHabilitada = false;

    @Column(name = "descargas_realizadas", nullable = false)
    private int descargasRealizadas = 0;

    @Column(name = "ultima_descarga_en")
    private LocalDateTime ultimaDescargaEn;

    @Column(name = "tarifa_estampado_id")
    private Long tarifaEstampadoId;

    @Column(name = "insumo_base_id")
    private Long insumoBaseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tecnica_aplicada", length = 30)
    private TecnicaEstampado tecnicaAplicada;

    @Column(name = "precio_unitario_aplicado", precision = 12, scale = 2)
    private BigDecimal precioUnitarioAplicado;

    @Column(name = "costo_unitario_aplicado", precision = 12, scale = 2)
    private BigDecimal costoUnitarioAplicado;

    @Column(name = "subtotal_decimal", precision = 12, scale = 2)
    private BigDecimal subtotalDecimal;

    @OneToMany(mappedBy = "pedidoItem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PedidoItemDiseno> disenos = new ArrayList<>();
}
