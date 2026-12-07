package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Security.PasswordChangeRequiredFilter;
import com.analista.mzsublimaciones.Security.UsuarioDetails;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class PasswordChangeRequiredFilterTest {

    private static final ZoneId BUENOS_AIRES = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Instant NOW_INSTANT = Instant.parse("2026-12-07T15:00:00Z");

    private Clock fixedClock;
    private PasswordChangeRequiredFilter filter;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(NOW_INSTANT, BUENOS_AIRES);
        filter = new PasswordChangeRequiredFilter(fixedClock);
        filterChain = mock(FilterChain.class);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Filtro clave temporal: bloquea APIs con 403 y redirige vistas a /clave-temporal mientras esté pendiente")
    void shouldBlockApiAndRedirectPages_whenPasswordChangeIsRequiredAndValid() throws Exception {
        // ARRANGE
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        usuario.setDebeCambiarClave(true);
        usuario.setClaveTemporalVence(LocalDateTime.now(fixedClock).plusHours(6));
        UsuarioDetails details = new UsuarioDetails(usuario, fixedClock);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities())
        );

        MockHttpServletRequest apiReq = new MockHttpServletRequest("GET", "/api/cliente/datos");
        MockHttpServletResponse apiRes = new MockHttpServletResponse();

        MockHttpServletRequest pageReq = new MockHttpServletRequest("GET", "/perfil");
        MockHttpServletResponse pageRes = new MockHttpServletResponse();

        // ACT
        filter.doFilter(apiReq, apiRes, filterChain);
        filter.doFilter(pageReq, pageRes, filterChain);

        // ASSERT
        assertEquals(403, apiRes.getStatus());
        assertTrue(apiRes.getContentAsString().contains("Debés cambiar tu contraseña para continuar."));
        assertEquals("/clave-temporal", pageRes.getRedirectedUrl());
        verify(filterChain, never()).doFilter(apiReq, apiRes);
        verify(filterChain, never()).doFilter(pageReq, pageRes);
    }

    @Test
    @DisplayName("Filtro clave temporal: permite rutas permitidas y assets públicos")
    void shouldAllowWhitelistedPathsAndAssets_whenPasswordChangeIsRequired() throws Exception {
        // ARRANGE
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        usuario.setDebeCambiarClave(true);
        usuario.setClaveTemporalVence(LocalDateTime.now(fixedClock).plusHours(6));
        UsuarioDetails details = new UsuarioDetails(usuario, fixedClock);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities())
        );

        MockHttpServletRequest changeApiReq = new MockHttpServletRequest("POST", "/api/auth/cambiar-clave-temporal");
        MockHttpServletResponse changeApiRes = new MockHttpServletResponse();
        MockHttpServletRequest cssReq = new MockHttpServletRequest("GET", "/css/tienda.css");
        MockHttpServletResponse cssRes = new MockHttpServletResponse();

        // ACT
        filter.doFilter(changeApiReq, changeApiRes, filterChain);
        filter.doFilter(cssReq, cssRes, filterChain);

        // ASSERT
        verify(filterChain).doFilter(changeApiReq, changeApiRes);
        verify(filterChain).doFilter(cssReq, cssRes);
    }

    @Test
    @DisplayName("Filtro clave temporal: limpia contexto y responde 401/redirige a / si la clave temporal venció")
    void shouldClearContextAndReturn401OrRedirectHome_whenTemporaryPasswordExpired() throws Exception {
        // ARRANGE
        Usuario usuario = new Usuario("Ana", "ana@mz.com", "hash", Rol.CLIENTE);
        usuario.setDebeCambiarClave(true);
        usuario.setClaveTemporalVence(LocalDateTime.now(fixedClock).minusMinutes(5));
        UsuarioDetails details = new UsuarioDetails(usuario, fixedClock);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities())
        );

        MockHttpServletRequest apiReq = new MockHttpServletRequest("GET", "/api/auth/me");
        MockHttpServletResponse apiRes = new MockHttpServletResponse();

        // ACT
        filter.doFilter(apiReq, apiRes, filterChain);

        // ASSERT
        assertEquals(401, apiRes.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, never()).doFilter(apiReq, apiRes);
    }
}
