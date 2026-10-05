package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.producto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<producto, Integer> {
    List<producto> findByPublicadoTrueAndStockGreaterThan(int stock);
    Optional<producto> findByNombreIgnoreCase(String nombre);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from producto p where p.id = :id")
    Optional<producto> findByIdForUpdate(@Param("id") int id);
}
