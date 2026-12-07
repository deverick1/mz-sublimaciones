package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
@Transactional
class UsuarioRepositoryAtomicLoginAttemptsTest {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    @DisplayName("Incremento atómico: suma intentos en BD y fija bloqueoLoginHasta al alcanzar el límite")
    void shouldIncrementAttemptsAndSetLockTimestampAtomically_whenThresholdReached() {
        // ARRANGE
        Usuario usuario = new Usuario("Test", "atomic-lock@mz.test", "$2a$10$hash", Rol.CLIENTE);
        usuario = usuarioRepository.saveAndFlush(usuario);
        LocalDateTime bloqueoHasta = LocalDateTime.of(2026, 12, 7, 16, 0, 0);

        // ACT
        for (int i = 0; i < 4; i++) {
            usuarioRepository.incrementarIntentosLogin(usuario.getId(), 5, bloqueoHasta);
        }
        Usuario antesDelLimite = usuarioRepository.findById(usuario.getId()).orElseThrow();
        usuarioRepository.incrementarIntentosLogin(usuario.getId(), 5, bloqueoHasta);
        Usuario enElLimite = usuarioRepository.findById(usuario.getId()).orElseThrow();

        // ASSERT
        assertEquals(4, antesDelLimite.getIntentosLoginFallidos());
        assertNull(antesDelLimite.getBloqueoLoginHasta());
        assertEquals(5, enElLimite.getIntentosLoginFallidos());
        assertNotNull(enElLimite.getBloqueoLoginHasta());
        assertEquals(bloqueoHasta, enElLimite.getBloqueoLoginHasta());
    }
}
