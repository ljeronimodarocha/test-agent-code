package com.estudo.jwtrlab.token;

/**
 * Configuração central do JWT do lab (Fase 7 / Task 01).
 *
 * Fonte única de secret/issuer/TTLs — valores que antes ficavam hardcoded
 * dentro do TokenService. Centralizar aqui prepara a Fase 2 (extração do
 * auth-service): este ponto vira a configuração do auth-service (binding de
 * application.properties / @ConfigurationProperties), sem tocar na lógica de
 * emissão/validação.
 *
 * Mantém os mesmos valores do lab original (contrato do ADR-005):
 * HS256, issuer "auth-lab", access 15 min, refresh 7 dias.
 */
public final class JwtLabConfig {

    /** Chave HMAC do HS256 (o lab simula o segredo do auth-service). */
    public static final String SECRET = "lab-secret-key-para-estudo-2026-mude";

    /** Identificador do emissor (claim iss). */
    public static final String ISSUER = "auth-lab";

    /** TTL do access token, em segundos (15 min). */
    public static final long ACCESS_TTL_SECONDS = 15 * 60;

    /** TTL do refresh token, em segundos (7 dias). */
    public static final long REFRESH_TTL_SECONDS = 7 * 24 * 60 * 60;

    private JwtLabConfig() {}
}