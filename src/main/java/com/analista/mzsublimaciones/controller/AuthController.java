package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.AuthResponse;
import com.analista.mzsublimaciones.dto.response.AuthSessionDto;
import com.analista.mzsublimaciones.dto.request.CambioClaveTemporalRequest;
import com.analista.mzsublimaciones.dto.request.LoginRequest;
import com.analista.mzsublimaciones.dto.request.RegistroRequest;
import com.analista.mzsublimaciones.config.JwtAuthFilter;
import com.analista.mzsublimaciones.service.AuthService;
import com.analista.mzsublimaciones.service.BlanqueoClaveService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final BlanqueoClaveService blanqueoClaveService;
    private final boolean cookieSecure;
    private final long jwtExpirationSeconds;

    @Autowired
    public AuthController(
            AuthService authService,
            BlanqueoClaveService blanqueoClaveService,
            @Value("${app.security.cookie-secure:false}") boolean cookieSecure,
            @Value("${jwt.expiration:86400000}") long jwtExpirationMs
    ) {
        this.authService = authService;
        this.blanqueoClaveService = blanqueoClaveService;
        this.cookieSecure = cookieSecure;
        this.jwtExpirationSeconds = Math.max(60L, jwtExpirationMs / 1000L);
    }

    public AuthController(
            AuthService authService,
            @Value("${app.security.cookie-secure:false}") boolean cookieSecure,
            @Value("${jwt.expiration:86400000}") long jwtExpirationMs
    ) {
        this(authService, null, cookieSecure, jwtExpirationMs);
    }

    @PostMapping("/registro")
    public ResponseEntity<AuthResponse> registro(@RequestBody RegistroRequest req) {
        AuthResponse response = authService.registrar(req);
        return okWithAuthCookie(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest req) {
        AuthResponse response = authService.login(req);
        return okWithAuthCookie(response);
    }

    @GetMapping("/me")
    public ResponseEntity<AuthSessionDto> sesionActual(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        return ResponseEntity.ok(authService.obtenerSesionActual(authentication.getName()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        ResponseCookie expiredCookie = buildAuthCookie("", 0L);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expiredCookie.toString())
                .header("Clear-Site-Data", "\"cookies\", \"storage\", \"cache\"")
                .build();
    }

    @PostMapping("/cambiar-clave-temporal")
    public ResponseEntity<AuthResponse> cambiarClaveTemporal(
            @RequestBody CambioClaveTemporalRequest req,
            Authentication authentication
    ) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesión");
        }
        if (blanqueoClaveService == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Servicio de cambio de clave no disponible");
        }
        blanqueoClaveService.cambiarClaveTemporal(
                authentication.getName(),
                req == null ? null : req.nuevaPassword(),
                req == null ? null : req.confirmarPassword()
        );
        return okWithAuthCookie(authService.emitirTokenTrasCambioClave(authentication.getName()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarError(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("error", ex.getReason() != null ? ex.getReason() : "Error de autenticación"));
    }

    private ResponseEntity<AuthResponse> okWithAuthCookie(AuthResponse response) {
        ResponseCookie authCookie = buildAuthCookie(response.token(), jwtExpirationSeconds);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookie.toString())
                .body(response);
    }

    private ResponseCookie buildAuthCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(JwtAuthFilter.AUTH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .sameSite("Lax")
                .maxAge(maxAgeSeconds)
                .build();
    }
}
