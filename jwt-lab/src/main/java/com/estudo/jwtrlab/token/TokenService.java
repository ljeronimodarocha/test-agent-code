package com.estudo.jwtrlab.token;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Emite e valida JWT (access/refresh) — lab da Fase 0 / Task 04 (ADR-005).
 * Claims: sub, roles, type (access/refresh), exp, iat, iss, jti.
 * HS256 com chave HMAC (o lab simula o auth-service emissor; na Fase 2 o
 * auth-service real emitira e o gateway validara).
 *
 * Fase 7 / Task 01: SECRET/ISSUER/TTLs centralizados em {@link JwtLabConfig}
 * (sem duplicação aqui). A API pública estática é mantida por ora (D-007); a
 * decisão de instanciar (componente) acontece na Fase 2, na extração do
 * auth-service. A chave HMAC continua computada uma única vez (static final).
 */
public final class TokenService {

    private static final SecretKey KEY =
            Keys.hmacShaKeyFor(JwtLabConfig.SECRET.getBytes(StandardCharsets.UTF_8));

    private TokenService() {}

    public static String issueAccessToken(String sub, List<String> roles) {
        return issue(sub, roles, "access", JwtLabConfig.ACCESS_TTL_SECONDS);
    }

    public static String issueRefreshToken(String sub) {
        return issue(sub, List.of(), "refresh", JwtLabConfig.REFRESH_TTL_SECONDS);
    }

    /** Emite com TTL customizado (usado para demonstrar expiracao no lab). */
    public static String issueWithTtl(String sub, List<String> roles, long ttlSeconds) {
        return issue(sub, roles, "access", ttlSeconds);
    }

    private static String issue(String sub, List<String> roles, String type, long ttlSeconds) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(JwtLabConfig.ISSUER)
                .subject(sub)
                .claim("roles", roles)
                .claim("type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(KEY)
                .compact();
    }

    /**
     * Valida assinatura + expiracao.
     * @return os claims se o token e valido.
     * @throws io.jsonwebtoken.JwtException se assinatura invalida ou expirado.
     */
    public static Claims validate(String token) {
        return Jwts.parser()
                .verifyWith(KEY)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}