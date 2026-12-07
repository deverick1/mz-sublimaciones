package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTokenVersionTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesTokenVersionSecretKeyMin32Bytes!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);
    }

    @Test
    @DisplayName("TokenVersion: incluye tokenVersion en el JWT y lo valida mientras coincida")
    void shouldEmbedAndValidateTokenVersion_whenTokenVersionMatchesUser() {
        // ARRANGE
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        usuario.setTokenVersion(3L);

        // ACT
        String token = jwtService.generarToken(usuario);

        // ASSERT
        assertEquals(3L, jwtService.extraerTokenVersion(token));
        assertTrue(jwtService.esTokenValido(token, "ana@mz.com", 3L));
        assertFalse(jwtService.esTokenValido(token, "ana@mz.com", 4L));
        assertFalse(jwtService.esTokenValido(token, "otro@mz.com", 3L));
    }
}
