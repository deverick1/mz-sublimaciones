package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(
        name = "tarifas_estampado",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_tarifa_categoria_tecnica_nombre",
                columnNames = {"tecnica", "categoria_producto", "nombre_estampa"}
        )
)
@Data
@NoArgsConstructor
public class TarifaEstampado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TecnicaEstampado tecnica;

    @Enumerated(EnumType.STRING)
    @Column(name = "categoria_producto", nullable = false, length = 30)
    private CategoriaProducto categoriaProducto = CategoriaProducto.TEXTIL;

    @Column(name = "nombre_estampa", nullable = false, length = 120)
    private String nombreEstampa;

    @Column(name = "medida_cm", nullable = false, length = 60)
    private String medidaCm;

    @Column(name = "entran_por_metro")
    private Integer entranPorMetro;

    @Column(name = "costo_insumo_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoInsumoTotal;

    @Column(name = "precio_tramo_1", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioTramo1;

    @Column(name = "precio_tramo_2", precision = 12, scale = 2)
    private BigDecimal precioTramo2;

    @Column(name = "precio_tramo_3", precision = 12, scale = 2)
    private BigDecimal precioTramo3;

    @Column(nullable = false)
    private boolean activo = true;
}
