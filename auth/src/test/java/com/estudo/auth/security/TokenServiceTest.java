package com.estudo.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Teste unitario da emissao/validacao de JWT do auth-service (Fase 11 / task 10).
 * Cobre: access e refresh com type distinto, claims (subject/email/role), round-trip
 * de verify, segredo errado rejeitado e expiracao rejeitada. Sem contexto Spring nem banco.
 */
class TokenServiceTest {

    private static final String SECRET = "segredo-de-teste-para-o-auth-service-0123456789";

    private final TokenService tokenService = new TokenService(SECRET);

    @Test
    void issueAccessCarregaTypeAccessESubjectERole() {
        String token = tokenService.issueAccess(7L, "ana@estudo.dev", "ADMIN");

        Claims claims = tokenService.verify(token);

        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.get("email", String.class)).isEqualTo("ana@estudo.dev");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(claims.get("type", String.class)).isEqualTo("access");
    }

    @Test
    void issueRefreshCarregaTypeRefresh() {
        String token = tokenService.issueRefresh(7L, "ana@estudo.dev", "USER");

        Claims claims = tokenService.verify(token);

        assertThat(claims.get("type", String.class)).isEqualTo("refresh");
        assertThat(claims.get("role", String.class)).isEqualTo("USER");
    }

    @Test
    void accessERefreshTemTypesDistintos() {
        // base do type-check: refresh rejeita access e vice-versa (AuthService.refresh/getMe)
        String access = tokenService.issueAccess(7L, "ana@estudo.dev", "USER");
        String refresh = tokenService.issueRefresh(7L, "ana@estudo.dev", "USER");

        assertThat(tokenService.verify(access).get("type", String.class))
                .isNotEqualTo(tokenService.verify(refresh).get("type", String.class));
    }

    @Test
    void segredoErradoRejeitaAToken() {
        String token = tokenService.issueAccess(7L, "ana@estudo.dev", "USER");
        TokenService outroSegredo = new TokenService("outro-segredo-completamente-diferente-9876543210");

        assertThatThrownBy(() -> outroSegredo.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenExpiradoEhRejeitado() {
        // forja um token assinado com o mesmo segredo, mas com expiracao no passado
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        long agora = System.currentTimeMillis();
        String expirado = Jwts.builder()
                .subject("7")
                .claim("type", "access")
                .issuedAt(new Date(agora - 7_200_000))
                .expiration(new Date(agora - 3_600_000))
                .signWith(key)
                .compact();

        assertThatThrownBy(() -> tokenService.verify(expirado)).isInstanceOf(ExpiredJwtException.class);
    }
}