package com.analista.mzsublimaciones.Model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "pedido_item_disenos")
@Getter
@Setter
@NoArgsConstructor
public class PedidoItemDiseno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_item_id", nullable = false)
    private PedidoItem pedidoItem;

    @Column(nullable = false)
    private int numeroUnidad;

    @Column(length = 500)
    private String nombreArchivo;

    @Column(length = 100)
    private String tipoContenido;

    @Column(nullable = false)
    private boolean disponible;

    @JsonIgnore
    @Column(length = 100, unique = true)
    private String claveAlmacenamiento;

    @JsonIgnore
    @Column(name = "clave_preview", length = 512)
    private String clavePreview;

    @Column(length = 500)
    private String notas;

    private LocalDateTime fechaExpiracion;

    public boolean isPreviewDisponible() {
        return disponible && clavePreview != null && !clavePreview.isBlank();
    }
}
