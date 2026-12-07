package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    private static final long PREVIEW_TOKEN_LIFETIME_MS = Duration.ofDays(30).toMillis();

    // Agregá en application.properties: jwt.secret=una-clave-larga-y-secreta
    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration:86400000}") // 24hs por defecto
    private long expirationMs;

    public String generarToken(Usuario usuario) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("rol", usuario.getRol().name());
        claims.put("nombre", usuario.getNombre());
        claims.put("tokenVersion", usuario.getTokenVersion() == null ? 0L : usuario.getTokenVersion());

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(usuario.getEmail())
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String extraerEmail(String token) {
        return extraerClaim(token, Claims::getSubject);
    }

    public String extraerRol(String token) {
        return extraerClaim(token, claims -> claims.get("rol", String.class));
    }

    public long extraerTokenVersion(String token) {
        Number version = extraerClaim(token, claims -> claims.get("tokenVersion", Number.class));
        return version == null ? 0L : version.longValue();
    }

    public boolean esTokenValido(String token, String email) {
        String emailDelToken = extraerEmail(token);
        return emailDelToken.equals(email) && !estaExpirado(token);
    }

    public boolean esTokenValido(String token, String email, long expectedTokenVersion) {
        if (!esTokenValido(token, email)) {
            return false;
        }
        return extraerTokenVersion(token) == expectedTokenVersion;
    }

    public String generarTokenPreview(String storageKey) {
        long ahora = System.currentTimeMillis();
        return Jwts.builder()
                .setSubject(storageKey)
                .claim("purpose", "cart-preview")
                .setIssuedAt(new Date(ahora))
                .setExpiration(new Date(ahora + PREVIEW_TOKEN_LIFETIME_MS))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean esTokenPreviewValido(String token, String storageKey) {
        if (token == null || token.isBlank() || storageKey == null || storageKey.isBlank()) {
            return false;
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return "cart-preview".equals(claims.get("purpose", String.class))
                    && storageKey.equals(claims.getSubject());
        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean estaExpirado(String token) {
        return extraerClaim(token, Claims::getExpiration).before(new Date());
    }

    private <T> T extraerClaim(String token, Function<Claims, T> resolver) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
        return resolver.apply(claims);
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secretKey.getBytes());
    }
}