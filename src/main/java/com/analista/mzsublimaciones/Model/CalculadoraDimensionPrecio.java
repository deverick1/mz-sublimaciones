package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "calculadora_dimension_precio")
public class CalculadoraDimensionPrecio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TecnicaEstampado tecnica;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(name = "medida_cm", nullable = false, length = 60)
    private String medidaCm;

    @Column(name = "entran_por_metro")
    private Integer entranPorMetro;

    @Column(name = "factor_hoja_a4", precision = 8, scale = 4)
    private BigDecimal factorHojaA4;

    @Column(name = "bajadas_plancha")
    private Integer bajadasPlancha;

    @Column(name = "costo_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoUnitario;

    @Column(name = "precio_tramo_1", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioTramo1;

    @Column(name = "precio_tramo_2", precision = 12, scale = 2)
    private BigDecimal precioTramo2;

    @Column(name = "precio_tramo_3", precision = 12, scale = 2)
    private BigDecimal precioTramo3;

    @Column(nullable = false)
    private boolean activo = true;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TecnicaEstampado getTecnica() {
        return tecnica;
    }

    public void setTecnica(TecnicaEstampado tecnica) {
        this.tecnica = tecnica;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getMedidaCm() {
        return medidaCm;
    }

    public void setMedidaCm(String medidaCm) {
        this.medidaCm = medidaCm;
    }

    public Integer getEntranPorMetro() {
        return entranPorMetro;
    }

    public void setEntranPorMetro(Integer entranPorMetro) {
        this.entranPorMetro = entranPorMetro;
    }

    public BigDecimal getFactorHojaA4() {
        return factorHojaA4;
    }

    public void setFactorHojaA4(BigDecimal factorHojaA4) {
        this.factorHojaA4 = factorHojaA4;
    }

    public Integer getBajadasPlancha() {
        return bajadasPlancha;
    }

    public void setBajadasPlancha(Integer bajadasPlancha) {
        this.bajadasPlancha = bajadasPlancha;
    }

    public BigDecimal getCostoUnitario() {
        return costoUnitario;
    }

    public void setCostoUnitario(BigDecimal costoUnitario) {
        this.costoUnitario = costoUnitario;
    }

    public BigDecimal getPrecioTramo1() {
        return precioTramo1;
    }

    public void setPrecioTramo1(BigDecimal precioTramo1) {
        this.precioTramo1 = precioTramo1;
    }

    public BigDecimal getPrecioTramo2() {
        return precioTramo2;
    }

    public void setPrecioTramo2(BigDecimal precioTramo2) {
        this.precioTramo2 = precioTramo2;
    }

    public BigDecimal getPrecioTramo3() {
        return precioTramo3;
    }

    public void setPrecioTramo3(BigDecimal precioTramo3) {
        this.precioTramo3 = precioTramo3;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
