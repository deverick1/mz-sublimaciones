package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Dto.AuthResponse;
import com.analista.mzsublimaciones.Dto.LoginRequest;
import com.analista.mzsublimaciones.Dto.RegistroRequest;
import com.analista.mzsublimaciones.Security.JwtAuthFilter;
import com.analista.mzsublimaciones.Service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final boolean cookieSecure;
    private final long jwtExpirationSeconds;

    public AuthController(
            AuthService authService,
            @Value("${app.security.cookie-secure:false}") boolean cookieSecure,
            @Value("${jwt.expiration:86400000}") long jwtExpirationMs
    ) {
        this.authService = authService;
        this.cookieSecure = cookieSecure;
        this.jwtExpirationSeconds = Math.max(60L, jwtExpirationMs / 1000L);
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

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        ResponseCookie expiredCookie = buildAuthCookie("", 0L);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expiredCookie.toString())
                .header("Clear-Site-Data", "\"cookies\", \"storage\", \"cache\"")
                .build();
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
