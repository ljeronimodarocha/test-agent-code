package com.estudo.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Emissao/validacao de JWT do auth-service (ADR-005): access (1h) + refresh (24h).
 * O segredo e compartilhado com o monolito (validacao local); na Fase 4 o gateway
 * formaliza a validacao e a propagacao em metadata gRPC.
 */
@Component
public class TokenService {

    private static final long ACCESS_EXPIRATION_MS = 3_600_000;      // 1h
    private static final long REFRESH_EXPIRATION_MS = 86_400_000;    // 24h

    private final SecretKey key;

    public TokenService(@Value("${auth.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String issueAccess(long userId, String email, String role) {
        return issue(userId, email, role, "access", ACCESS_EXPIRATION_MS);
    }

    public String issueRefresh(long userId, String email, String role) {
        return issue(userId, email, role, "refresh", REFRESH_EXPIRATION_MS);
    }

    private String issue(long userId, String email, String role, String type, long expirationMs) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("role", role)
                .claim("type", type)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    /** Valida e devolve os claims; lanca em caso de token invalido/expirado. */
    public Claims verify(String token) {
        return Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload();
    }
}