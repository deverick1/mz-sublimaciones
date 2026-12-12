package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TipoProducto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {
    List<Producto> findByPublicadoTrueAndStockGreaterThan(int stock);
    Optional<Producto> findByNombreIgnoreCase(String nombre);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> findByIdForUpdate(@Param("id") int id);

    List<Producto> findByActivoTrueOrderByNombreAsc();

    List<Producto> findByTipoAndActivoTrueOrderByNombreAsc(TipoProducto tipo);

    @Query("select count(p) from Pedido p where p.producto.id = :productoId")
    long countPedidosAsociados(@Param("productoId") int productoId);

    @Query("select count(i) from PedidoItem i where i.productoId = :productoId or (i.variante is not null and i.variante.producto.id = :productoId)")
    long countItemsPedidoAsociados(@Param("productoId") int productoId);

    @Query("""
            select p from Producto p
            left join fetch p.insumoBase
            where p.activo = true
              and p.publicado = true
              and (:categoria is null or p.categoriaComercial = :categoria)
              and (:tipo is null or p.tipo = :tipo)
            order by p.nombre asc
            """)
    List<Producto> findCatalogoPublico(
            @Param("categoria") CategoriaProducto categoria,
            @Param("tipo") TipoProducto tipo
    );
}
