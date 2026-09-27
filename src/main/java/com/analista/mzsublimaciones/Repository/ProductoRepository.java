package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<producto, Integer> {
    List<producto> findByPublicadoTrueAndStockGreaterThan(int stock);
    Optional<producto> findByNombreIgnoreCase(String nombre);
}
