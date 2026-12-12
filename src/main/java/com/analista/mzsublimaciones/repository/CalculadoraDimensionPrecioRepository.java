package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.CalculadoraDimensionPrecio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CalculadoraDimensionPrecioRepository extends JpaRepository<CalculadoraDimensionPrecio, Long> {

    List<CalculadoraDimensionPrecio> findByActivoTrueOrderByTecnicaAscIdAsc();
}
