package com.analista.mzsublimaciones.Security;

import com.analista.mzsublimaciones.Model.Usuario;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;

@Component
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_PATHS = Set.of(
            "/clave-temporal",
            "/api/auth/me",
            "/api/auth/login",
            "/api/auth/logout",
            "/api/auth/cambiar-clave-temporal"
    );

    private final Clock clock;

    public PasswordChangeRequiredFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UsuarioDetails usuarioDetails)) {
            filterChain.doFilter(request, response);
            return;
        }

        Usuario usuario = usuarioDetails.getUsuario();
        if (!usuario.isDebeCambiarClave()) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("OPTIONS".equals(request.getMethod()) || isPublicAsset(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        LocalDateTime vence = usuario.getClaveTemporalVence();
        if (vence == null || !vence.isAfter(LocalDateTime.now(clock))) {
            SecurityContextHolder.clearContext();
            if (path.startsWith("/api/")) {
                writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "La clave temporal venció, pedí que te la blanqueen de nuevo.");
            } else {
                response.sendRedirect("/");
            }
            return;
        }

        if (ALLOWED_PATHS.contains(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        if (path.startsWith("/api/")) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Debés cambiar tu contraseña para continuar.");
        } else {
            response.sendRedirect("/clave-temporal");
        }
    }

    private boolean isPublicAsset(String path) {
        return path.startsWith("/css/")
                || path.startsWith("/js/")
                || path.startsWith("/img/")
                || path.equals("/favicon.ico");
    }

    private void writeJsonError(HttpServletResponse response, int status, String error) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":\"" + error + "\"}");
    }
}
