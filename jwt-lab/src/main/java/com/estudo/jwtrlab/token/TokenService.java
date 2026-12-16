package com.estudo.jwtrlab.token;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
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

    /**
     * Parser de validacao cacheado (Fase 7 / Task 03). O JwtParser do jjwt 0.12
     * eh imutavel e thread-safe, entao eh computado uma unica vez e reutilizado
     * — evita reconstruir o parser a cada chamada de validate(). Pre-requisito
     * para reuso sob concorrencia no auth-service (Fase 2) e no gateway (Fase 4).
     */
    private static final JwtParser PARSER = Jwts.parser().verifyWith(KEY).build();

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
     * Valida assinatura + expiracao usando o parser cacheado ({@link #PARSER}).
     * @return os claims se o token e valido.
     * @throws io.jsonwebtoken.JwtException se assinatura invalida ou expirado.
     */
    public static Claims validate(String token) {
        return PARSER.parseSignedClaims(token).getPayload();
    }
}