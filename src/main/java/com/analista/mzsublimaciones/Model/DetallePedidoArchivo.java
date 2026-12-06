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
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;

@Entity
@Table(name = "detalle_pedido_archivos")
@Data
@NoArgsConstructor
public class DetallePedidoArchivo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_item_id", nullable = false)
    private PedidoItem pedidoItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CaraDiseno cara;

    @Column(name = "storage_key", nullable = false, unique = true, length = 512)
    private String storageKey;

    @Column(name = "nombre_original", nullable = false, length = 255)
    private String nombreOriginal;

    @Column(name = "content_type", length = 120)
    private String contentType;

    @Column(name = "tamano_bytes")
    private Long tamanoBytes;

    @Column(name = "pos_x_pct", precision = 6, scale = 2)
    private BigDecimal posXPct;

    @Column(name = "pos_y_pct", precision = 6, scale = 2)
    private BigDecimal posYPct;

    @Column(name = "angulo_grados", precision = 6, scale = 2)
    private BigDecimal anguloGrados;

    @Column(name = "ancho_cm", precision = 6, scale = 2)
    private BigDecimal anchoCm;

    @Column(name = "alto_cm", precision = 6, scale = 2)
    private BigDecimal altoCm;

    @Column(name = "dpi_calculado")
    private Integer dpiCalculado;

    @Column(name = "preview_storage_key", length = 512)
    private String previewStorageKey;
}
