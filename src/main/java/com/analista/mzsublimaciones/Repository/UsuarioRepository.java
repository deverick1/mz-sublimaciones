package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Usuario u
            SET u.bloqueoLoginHasta = CASE
                    WHEN u.intentosLoginFallidos + 1 >= :limite THEN :bloqueoHasta
                    ELSE u.bloqueoLoginHasta
                END,
                u.intentosLoginFallidos = u.intentosLoginFallidos + 1
            WHERE u.id = :id
            """)
    int incrementarIntentosLogin(
            @Param("id") Long id,
            @Param("limite") int limite,
            @Param("bloqueoHasta") LocalDateTime bloqueoHasta
    );
}