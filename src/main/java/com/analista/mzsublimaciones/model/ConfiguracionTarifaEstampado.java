package com.analista.mzsublimaciones.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "configuracion_tarifa_estampado")
public class ConfiguracionTarifaEstampado {

    public static final long CONFIG_ID = 1L;

    @Id
    private Long id = CONFIG_ID;

    @Column(name = "precio_bajada_plancha", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioBajadaPlancha;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public BigDecimal getPrecioBajadaPlancha() {
        return precioBajadaPlancha;
    }

    public void setPrecioBajadaPlancha(BigDecimal precioBajadaPlancha) {
        this.precioBajadaPlancha = precioBajadaPlancha;
    }

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(LocalDateTime actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
