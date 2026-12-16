package com.estudo.monolith.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/** Emissao/validacao de JWT simples (sem gateway nesta fase). */
@Component
public class TokenService {

    private static final String SECRET = "monolito-secretario-dev-apenas-para-o-estudo-2026!";
    private static final long EXPIRATION_MS = 3_600_000; // 1h

    private final SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    public String issue(long userId, String email) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + EXPIRATION_MS))
                .signWith(key)
                .compact();
    }

    /** Valida o token e devolve o userId do subject; lanca em caso de erro. */
    public long verifyUserId(String token) {
        var claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload();
        return Long.parseLong(claims.getSubject());
    }
}