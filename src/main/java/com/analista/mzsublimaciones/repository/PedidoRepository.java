package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {
    List<Pedido> findByClienteId(int clienteId);

    List<Pedido> findByClienteIdAndEstado(int clienteId, String estado);

    List<Pedido> findByClienteIdAndEstadoNot(int clienteId, String estado);

    List<Pedido> findByClienteIdAndEstadoNotOrderByIdDesc(int clienteId, String estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> findByIdForUpdate(@Param("id") int id);

    Optional<Pedido> findByCodigo(String codigo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.codigo = :codigo")
    Optional<Pedido> findByCodigoForUpdate(@Param("codigo") String codigo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p order by p.id")
    List<Pedido> findAllForUpdate();

    @Query("select p from Pedido p where p.fechaInicioProduccion <= :limite and p.fotoDiseno is not null")
    List<Pedido> findByFechaInicioProduccionBeforeWithLegacyDesign(@Param("limite") LocalDateTime limite);

    @Query("""
            select p from Pedido p
            left join fetch p.cliente
            where p.estadoV3 is not null
              and (:estadoV3 is null or p.estadoV3 = :estadoV3)
              and (:requiereReposicion is null or p.requiereReposicion = :requiereReposicion)
              and (:canal is null or p.canal = :canal)
            order by p.requiereReposicion desc, p.fechaCreacion asc, p.id asc
            """)
    List<Pedido> findColaTaller(
            @Param("estadoV3") EstadoPedidoV3 estadoV3,
            @Param("requiereReposicion") Boolean requiereReposicion,
            @Param("canal") CanalPedido canal
    );
}
