package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.ProductoVariante;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoVarianteRepository extends JpaRepository<ProductoVariante, Long> {
    List<ProductoVariante> findByProductoId(int productoId);
}
