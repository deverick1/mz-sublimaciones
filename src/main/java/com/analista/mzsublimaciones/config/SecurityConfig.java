package com.analista.mzsublimaciones.config;

import com.analista.mzsublimaciones.Security.JwtAuthFilter;
import com.analista.mzsublimaciones.Security.PasswordChangeRequiredFilter;
import com.analista.mzsublimaciones.Service.CustomUserDetailService;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {

    private final CustomUserDetailService userDetailService;
    private final JwtAuthFilter jwtAuthFilter;
    private final PasswordChangeRequiredFilter passwordChangeRequiredFilter;

    public SecurityConfig(
            CustomUserDetailService userDetailService,
            JwtAuthFilter jwtAuthFilter,
            PasswordChangeRequiredFilter passwordChangeRequiredFilter
    ) {
        this.userDetailService = userDetailService;
        this.jwtAuthFilter = jwtAuthFilter;
        this.passwordChangeRequiredFilter = passwordChangeRequiredFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Permitir re-despacho interno ASYNC de StreamingResponseBody tras autenticar el REQUEST inicial
                .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                // el login/registro, almacenamiento público y la tienda son de acceso público
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/auth/cambiar-clave-temporal").hasRole("CLIENTE")
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/publico/checkout/**").hasAnyRole("CLIENTE", "ADMIN")
                .requestMatchers("/api/publico/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/storage/public/**").permitAll()

                // [SEG-01 / M01 / M02] Niveles de acceso por 3 roles (ADMIN, EMPLEADO, CLIENTE)
                .requestMatchers("/api/pedidos/**").hasAnyRole("ADMIN", "EMPLEADO")
                .requestMatchers("/api/pagos/**").hasAnyRole("ADMIN", "EMPLEADO")
                .requestMatchers("/api/clientes/**").hasAnyRole("ADMIN", "EMPLEADO")
                .requestMatchers(HttpMethod.GET, "/api/insumos-base/consumibles").hasAnyRole("ADMIN", "EMPLEADO")
                .requestMatchers(HttpMethod.POST, "/api/insumos-base/*/consumo").hasAnyRole("ADMIN", "EMPLEADO")
                .requestMatchers("/api/insumos-base/**").hasRole("ADMIN")
                .requestMatchers("/api/insumos/**").hasRole("ADMIN")
                .requestMatchers("/api/reportes/**").hasRole("ADMIN")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                // perfil y descargas protegidas del cliente
                .requestMatchers("/api/cliente/**", "/cliente/packs/**").hasAnyRole("CLIENTE", "ADMIN")

                // páginas Thymeleaf y assets estáticos
                .anyRequest().permitAll()
            )
            .authenticationProvider(authenticationProvider())
            .headers(headers -> headers
                .contentTypeOptions(Customizer.withDefaults())
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(referrer -> referrer
                    .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .addHeaderWriter(new StaticHeadersWriter(
                    "Permissions-Policy",
                    "camera=(), geolocation=(), microphone=(), focus-without-user-activation=()"))
                .addHeaderWriter(new StaticHeadersWriter(
                    "Content-Security-Policy",
                    "default-src 'self'; "
                        + "script-src 'self' https://unpkg.com https://cdnjs.cloudflare.com; "
                        + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com https://unpkg.com; "
                        + "font-src 'self' https://fonts.gstatic.com data:; "
                        + "img-src 'self' data: blob: https://tile.openstreetmap.org https://*.tile.openstreetmap.org https://unpkg.com https:; "
                        + "connect-src 'self' https://tile.openstreetmap.org https://*.tile.openstreetmap.org; "
                        + "object-src 'none'; "
                        + "base-uri 'none'; "
                        + "frame-ancestors 'none'; "
                        + "form-action 'self'"))
                .addHeaderWriter(new StaticHeadersWriter(
                    "Cross-Origin-Opener-Policy",
                    "same-origin-allow-popups"))
            )
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, ex) ->
                    writeJson(response, HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión"))
                .accessDeniedHandler((request, response, ex) ->
                    writeJson(response, HttpStatus.FORBIDDEN, "No tenés permisos para esta operación"))
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(passwordChangeRequiredFilter, JwtAuthFilter.class);

        return http.build();
    }

    private static void writeJson(HttpServletResponse response, HttpStatus status, String mensaje)
            throws IOException {

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"" + mensaje + "\"}");
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
