package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.MovimientoStock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimientoStockRepository extends JpaRepository<MovimientoStock, Long> {

    List<MovimientoStock> findByInsumoBaseIdOrderByFechaDesc(Long insumoBaseId);
}
