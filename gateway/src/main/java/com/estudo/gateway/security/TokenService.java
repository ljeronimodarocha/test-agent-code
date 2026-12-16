package com.estudo.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Validacao do JWT recebido pela borda (ADR-005). O segredo eh o mesmo do
 * auth-service (emissor dos tokens) e do monolito (referencia). A validacao
 * formal (assinatura + expiracao + propagacao em metadata gRPC) e a Fase 4 /
 * Task 02; nesta task o token eh usado para extrair o userId das rotas
 * protegidas.
 */
@Component
public class TokenService {

    private final SecretKey key;

    public TokenService(@Value("${gateway.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** Valida assinatura + expiracao e devolve os claims; lanca em caso de erro. */
    public Claims verify(String token) {
        return Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long userId(Claims claims) {
        return Long.parseLong(claims.getSubject());
    }
}