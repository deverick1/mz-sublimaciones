package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TarifaEstampadoRepository extends JpaRepository<TarifaEstampado, Long> {

    List<TarifaEstampado> findByActivoTrueOrderByTecnicaAscIdAsc();

    List<TarifaEstampado> findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado tecnica);

    boolean existsByTecnicaAndNombreEstampaIgnoreCase(TecnicaEstampado tecnica, String nombreEstampa);

    boolean existsByTecnicaAndNombreEstampaIgnoreCaseAndIdNot(
            TecnicaEstampado tecnica,
            String nombreEstampa,
            Long id
    );
}
