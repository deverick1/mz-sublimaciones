package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.ProductoVariante;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoVarianteRepository extends JpaRepository<ProductoVariante, Long> {
    List<ProductoVariante> findByProductoId(int productoId);
}
