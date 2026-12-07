package com.analista.mzsublimaciones.Security;

import com.analista.mzsublimaciones.Service.CustomUserDetailService;
import com.analista.mzsublimaciones.Service.JwtService;

import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String AUTH_COOKIE_NAME = "MZ_AUTH_TOKEN";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final CustomUserDetailService userDetailService;

    public JwtAuthFilter(JwtService jwtService, CustomUserDetailService userDetailService) {
        this.jwtService = jwtService;
        this.userDetailService = userDetailService;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String jwt = resolverToken(request);

        if (jwt != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            autenticar(jwt, request);
        }

        filterChain.doFilter(request, response);
    }

    private String resolverToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            String bearerToken = authHeader.substring(BEARER_PREFIX.length()).trim();
            if (!bearerToken.isEmpty()) {
                return bearerToken;
            }
        }

        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AUTH_COOKIE_NAME.equals(cookie.getName())
                        && cookie.getValue() != null
                        && !cookie.getValue().isBlank()) {
                    return cookie.getValue().trim();
                }
            }
        }
        return null;
    }

    /**
     * Un token vencido, manipulado o con otro formato no es un error 500:
     * es simplemente "no hay sesión".
     */
    private void autenticar(String jwt, HttpServletRequest request) {
        try {
            String email = jwtService.extraerEmail(jwt);
            if (email == null) {
                return;
            }

            UserDetails userDetails = userDetailService.loadUserByUsername(email);
            if (!userDetails.isEnabled()) {
                return;
            }
            long tokenVersion = userDetails instanceof UsuarioDetails usuarioDetails
                    && usuarioDetails.getUsuario().getTokenVersion() != null
                    ? usuarioDetails.getUsuario().getTokenVersion()
                    : 0L;
            if (!jwtService.esTokenValido(jwt, email, tokenVersion)) {
                return;
            }

            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);
        } catch (JwtException | UsernameNotFoundException | IllegalArgumentException ex) {
            log.debug("Token rechazado por {}", ex.getClass().getSimpleName());
            SecurityContextHolder.clearContext();
        }
    }
}
