package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TarifaEstampado;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TarifaEstampadoRepository extends JpaRepository<TarifaEstampado, Long> {

    List<TarifaEstampado> findByActivoTrueOrderByTecnicaAscIdAsc();

    List<TarifaEstampado> findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado tecnica);

    List<TarifaEstampado> findByActivoTrueAndTecnicaAndCategoriaProductoOrderByIdAsc(
            TecnicaEstampado tecnica,
            CategoriaProducto categoriaProducto
    );

    boolean existsByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
            TecnicaEstampado tecnica,
            CategoriaProducto categoriaProducto,
            String nombreEstampa
    );

    boolean existsByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCaseAndIdNot(
            TecnicaEstampado tecnica,
            CategoriaProducto categoriaProducto,
            String nombreEstampa,
            Long id
    );

    Optional<TarifaEstampado> findFirstByTecnicaAndCategoriaProductoAndNombreEstampaIgnoreCase(
            TecnicaEstampado tecnica,
            CategoriaProducto categoriaProducto,
            String nombreEstampa
    );
}
