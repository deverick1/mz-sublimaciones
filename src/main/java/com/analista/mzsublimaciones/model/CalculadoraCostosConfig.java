package com.analista.mzsublimaciones.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "calculadora_costos_config")
public class CalculadoraCostosConfig {

    @Id
    private Long id;

    @Column(name = "costo_metro_dtf", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoMetroDtf;

    @Column(name = "margen_dtf_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal margenDtfPct;

    @Column(name = "merma_dtf_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal mermaDtfPct;

    @Column(name = "redondeo_dtf", nullable = false)
    private Integer redondeoDtf;

    @Column(name = "costo_hoja_a4_sublimacion", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoHojaA4Sublimacion;

    @Column(name = "costo_bajada_plancha", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoBajadaPlancha;

    @Column(name = "margen_sub_tramo1_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal margenSubTramo1Pct;

    @Column(name = "margen_sub_tramo2_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal margenSubTramo2Pct;

    @Column(name = "margen_sub_tramo3_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal margenSubTramo3Pct;

    @Column(name = "redondeo_sublimacion", nullable = false)
    private Integer redondeoSublimacion;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public BigDecimal getCostoMetroDtf() {
        return costoMetroDtf;
    }

    public void setCostoMetroDtf(BigDecimal costoMetroDtf) {
        this.costoMetroDtf = costoMetroDtf;
    }

    public BigDecimal getMargenDtfPct() {
        return margenDtfPct;
    }

    public void setMargenDtfPct(BigDecimal margenDtfPct) {
        this.margenDtfPct = margenDtfPct;
    }

    public BigDecimal getMermaDtfPct() {
        return mermaDtfPct;
    }

    public void setMermaDtfPct(BigDecimal mermaDtfPct) {
        this.mermaDtfPct = mermaDtfPct;
    }

    public Integer getRedondeoDtf() {
        return redondeoDtf;
    }

    public void setRedondeoDtf(Integer redondeoDtf) {
        this.redondeoDtf = redondeoDtf;
    }

    public BigDecimal getCostoHojaA4Sublimacion() {
        return costoHojaA4Sublimacion;
    }

    public void setCostoHojaA4Sublimacion(BigDecimal costoHojaA4Sublimacion) {
        this.costoHojaA4Sublimacion = costoHojaA4Sublimacion;
    }

    public BigDecimal getCostoBajadaPlancha() {
        return costoBajadaPlancha;
    }

    public void setCostoBajadaPlancha(BigDecimal costoBajadaPlancha) {
        this.costoBajadaPlancha = costoBajadaPlancha;
    }

    public BigDecimal getMargenSubTramo1Pct() {
        return margenSubTramo1Pct;
    }

    public void setMargenSubTramo1Pct(BigDecimal margenSubTramo1Pct) {
        this.margenSubTramo1Pct = margenSubTramo1Pct;
    }

    public BigDecimal getMargenSubTramo2Pct() {
        return margenSubTramo2Pct;
    }

    public void setMargenSubTramo2Pct(BigDecimal margenSubTramo2Pct) {
        this.margenSubTramo2Pct = margenSubTramo2Pct;
    }

    public BigDecimal getMargenSubTramo3Pct() {
        return margenSubTramo3Pct;
    }

    public void setMargenSubTramo3Pct(BigDecimal margenSubTramo3Pct) {
        this.margenSubTramo3Pct = margenSubTramo3Pct;
    }

    public Integer getRedondeoSublimacion() {
        return redondeoSublimacion;
    }

    public void setRedondeoSublimacion(Integer redondeoSublimacion) {
        this.redondeoSublimacion = redondeoSublimacion;
    }

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(LocalDateTime actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
