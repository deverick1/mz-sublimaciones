package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.InsumoBase;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InsumoBaseRepository extends JpaRepository<InsumoBase, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InsumoBase i where i.id = :id")
    Optional<InsumoBase> findByIdForUpdate(@Param("id") Long id);

    List<InsumoBase> findByActivoTrueOrderByNombreAsc();

    List<InsumoBase> findByActivoTrueAndCategoriaOrderByNombreAsc(CategoriaInsumo categoria);

    List<InsumoBase> findByActivoTrueAndEsConsumibleTrueOrderByNombreAsc();

    List<InsumoBase> findByActivoTrueAndStockActualLessThanOrderByStockActualAsc(int threshold);

    @Query("select i from InsumoBase i where i.activo = true and i.stockActual >= 0 and i.stockActual <= i.stockMinimo order by i.stockActual asc")
    List<InsumoBase> findActivosBajoMinimo();
}
