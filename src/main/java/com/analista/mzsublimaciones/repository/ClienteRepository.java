package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ClienteRepository extends JpaRepository<Cliente, Integer> {

    Optional<Cliente> findByEmailIgnoreCase(String email);

    Optional<Cliente> findFirstByTelefonoOrderByIdAsc(String telefono);

    Optional<Cliente> findByUsuarioId(Long usuarioId);
}
