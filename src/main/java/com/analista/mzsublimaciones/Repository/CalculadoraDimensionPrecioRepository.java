package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.CalculadoraDimensionPrecio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CalculadoraDimensionPrecioRepository extends JpaRepository<CalculadoraDimensionPrecio, Long> {

    List<CalculadoraDimensionPrecio> findByActivoTrueOrderByTecnicaAscIdAsc();
}
