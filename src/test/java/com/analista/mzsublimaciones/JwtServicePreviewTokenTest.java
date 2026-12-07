package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServicePreviewTokenTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesPreviewTestSecretKeyMin32Bytes2026!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);
    }

    @Test
    @DisplayName("Preview JWT: genera y valida token firmado para el storageKey exacto")
    void shouldGenerateAndValidatePreviewToken_whenStorageKeyMatches() {
        // ARRANGE
        String storageKey = "private/disenos-clientes/mockup-frente-123.png";

        // ACT
        String token = jwtService.generarTokenPreview(storageKey);

        // ASSERT
        assertNotNull(token);
        assertTrue(jwtService.esTokenPreviewValido(token, storageKey));
    }

    @Test
    @DisplayName("Preview JWT: rechaza token si el storageKey no coincide, está vacío o el token es de autenticación")
    void shouldRejectPreviewToken_whenKeyMismatchesOrPurposeDiffers() {
        // ARRANGE
        String storageKey = "private/disenos-clientes/mockup-frente-123.png";
        String tokenPreview = jwtService.generarTokenPreview(storageKey);
        Usuario cliente = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        String authJwt = jwtService.generarToken(cliente);

        // ACT & ASSERT
        assertFalse(jwtService.esTokenPreviewValido(tokenPreview, "private/disenos-clientes/otro.png"));
        assertFalse(jwtService.esTokenPreviewValido("token-invalido", storageKey));
        assertFalse(jwtService.esTokenPreviewValido("", storageKey));
        assertFalse(jwtService.esTokenPreviewValido(tokenPreview, ""));
        assertFalse(jwtService.esTokenPreviewValido(authJwt, storageKey));
    }
}
