package com.estudo.gateway.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Teste unitario da validacao do JWT na borda do gateway (Fase 11 / task 10).
 * Cobre: verify devolve os claims, userId extrai o subject, segredo errado e
 * expiracao sao rejeitados. Sem contexto Spring.
 */
class TokenServiceTest {

    private static final String SECRET = "segredo-compartilhado-entre-auth-e-gateway-0123456789";

    private final TokenService tokenService = new TokenService(SECRET);

    private String token(long userId, String role, long expiracaoMs) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        long agora = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(new Date(agora))
                .expiration(new Date(agora + expiracaoMs))
                .signWith(key)
                .compact();
    }

    @Test
    void verifyDevolveClaimsESubject() {
        String token = token(7L, "ADMIN", 3_600_000);

        var claims = tokenService.verify(token);

        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
    }

    @Test
    void userIdExtraiOSubjectComoLong() {
        String token = token(42L, "USER", 3_600_000);

        long userId = tokenService.userId(tokenService.verify(token));

        assertThat(userId).isEqualTo(42L);
    }

    @Test
    void segredoErradoRejeita() {
        String token = token(7L, "USER", 3_600_000);
        TokenService outroSegredo = new TokenService("outro-segredo-completamente-diferente-1234567890");

        assertThatThrownBy(() -> outroSegredo.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenExpiradoRejeita() {
        String expirado = token(7L, "USER", -3_600_000); // expiracao ja no passado

        assertThatThrownBy(() -> tokenService.verify(expirado)).isInstanceOf(ExpiredJwtException.class);
    }
}