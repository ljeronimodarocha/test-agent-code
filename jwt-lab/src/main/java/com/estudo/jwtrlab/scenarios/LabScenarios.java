package com.estudo.jwtrlab.scenarios;

import com.estudo.jwtrlab.token.TokenService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Os 5 cenarios do lab JWT (Fase 7 / Task 02), cada um num metodo nomeado que
 * retorna um {@link ScenarioResult}. A logica de verificacao (assertions) fica
 * aqui; os prints ficam no runner (JwtLabMain). Isso permite a Task 04
 * reutilizar os mesmos metodos em testes JUnit sem duplicar a logica.
 *
 * Comportamento preservado do lab original (ADR-005): bcrypt, emissao
 * access/refresh, propagacao em metadata, expiracao e assinatura adulterada.
 */
public final class LabScenarios {

    /** Resultado de um cenario: nome, se passou e um detalhe legivel. */
    public record ScenarioResult(String nome, boolean passou, String detalhe) {}

    // --- dados de exemplo (antes valores magicos, agora constantes) ---
    static final String EXAMPLE_USER = "user-estudo";
    static final String EXAMPLE_PASSWORD = "segredo-lab";
    /** Prefixo do scheme no metadata "authorization". */
    static final String BEARER_PREFIX = "Bearer ";
    /** Indice do caractere adulterado no payload (cenario de assinatura). */
    static final int TAMPER_INDEX = 5;
    /** TTL do token do cenario de expiracao (Task 03 o torna deterministico). */
    static final long EXPIRED_TTL_SECONDS = 1;
    /** Espera antes da validacao do expirado (Task 03 remove o sleep). */
    static final long EXPIRATION_WAIT_MS = 2000;
    /** Tamanho do truncado dos tokens na saida didatica. */
    static final int TRUNCATE_LENGTH = 40;

    private LabScenarios() {}

    /** 1. Login com bcrypt: encode + matches da senha de exemplo. */
    public static ScenarioResult loginBcrypt() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String hashArmazenado = encoder.encode(EXAMPLE_PASSWORD);
        boolean senhaOk = encoder.matches(EXAMPLE_PASSWORD, hashArmazenado);
        return new ScenarioResult("Login (bcrypt)", senhaOk,
                "login user=" + EXAMPLE_USER + " | senha conferida=" + senhaOk);
    }

    /** 2. Emissao de access + refresh: emite, valida e retorna os claims observados. */
    public static ScenarioResult emissaoAccessRefresh() {
        String access = TokenService.issueAccessToken(EXAMPLE_USER, List.of("USER", "ADMIN"));
        String refresh = TokenService.issueRefreshToken(EXAMPLE_USER);
        Claims accessClaims = TokenService.validate(access);
        Claims refreshClaims = TokenService.validate(refresh);
        boolean ok = EXAMPLE_USER.equals(accessClaims.getSubject())
                && "access".equals(accessClaims.get("type"))
                && "refresh".equals(refreshClaims.get("type"));
        String detalhe = "access  (truncado): " + truncate(access) + "...\n"
                + "refresh (truncado): " + truncate(refresh) + "...\n"
                + "access claims:  sub=" + accessClaims.getSubject()
                + " roles=" + accessClaims.get("roles")
                + " type=" + accessClaims.get("type")
                + " exp=" + accessClaims.getExpiration() + "\n"
                + "refresh claims: sub=" + refreshClaims.getSubject()
                + " type=" + refreshClaims.get("type");
        return new ScenarioResult("Emissao de access + refresh", ok, detalhe);
    }

    /** 3. Propagacao: grava o token em metadata "authorization: Bearer <token>" e valida fora do emissor. */
    public static ScenarioResult propagacaoMetadata() {
        String access = TokenService.issueAccessToken(EXAMPLE_USER, List.of("USER", "ADMIN"));
        Map<String, String> metadata = new HashMap<>();            // simula metadados gRPC
        metadata.put("authorization", BEARER_PREFIX + access);      // servico A grava
        String received = metadata.get("authorization");            // servico B le
        String tokenFromMetadata = received.substring(BEARER_PREFIX.length());
        Claims propagated = TokenService.validate(tokenFromMetadata);
        boolean ok = EXAMPLE_USER.equals(propagated.getSubject())
                && propagated.get("roles") != null;
        return new ScenarioResult("Propagacao (servico A -> metadata -> servico B)", ok,
                "servico B validou token propagado: sub=" + propagated.getSubject()
                + " roles=" + propagated.get("roles"));
    }

    /** 4. Token expirado: emite com TTL vencido e confirma a rejeicao. */
    public static ScenarioResult tokenExpirado() {
        String expirado = TokenService.issueWithTtl(EXAMPLE_USER, List.of("USER"), EXPIRED_TTL_SECONDS);
        aguardarExpiracao();
        return expectRejected("Token expirado", () -> TokenService.validate(expirado));
    }

    /** 5. Assinatura/claims alterados: adultera o payload e confirma a rejeicao. */
    public static ScenarioResult assinaturaAdulterada() {
        String access = TokenService.issueAccessToken(EXAMPLE_USER, List.of("USER", "ADMIN"));
        return expectRejected("Assinatura/claims alterados",
                () -> TokenService.validate(tamperPayload(access)));
    }

    // --- helpers de verificacao ---

    /**
     * Valida um token esperando REJEICAO (JwtException). Centraliza a
     * verificacao de rejeicao — sem "FALHA: ..." espalhado pelo codigo.
     * @return ScenarioResult com passou=true se houve JwtException.
     */
    static ScenarioResult expectRejected(String nome, Supplier<Claims> validation) {
        try {
            validation.get();
            return new ScenarioResult(nome, false, "FALHA: esperado rejeicao, mas o token passou");
        } catch (JwtException e) {
            return new ScenarioResult(nome, true,
                    "rejeitado como esperado: " + e.getClass().getSimpleName() + " - " + e.getMessage());
        }
    }

    /** Espera o TTL vencer (mecanismo atual; a Task 03 o torna deterministico). */
    private static void aguardarExpiracao() {
        try {
            Thread.sleep(EXPIRATION_WAIT_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String truncate(String token) {
        return token.substring(0, TRUNCATE_LENGTH);
    }

    /** Altera um caractere do payload -> a assinatura deixa de bater. */
    private static String tamperPayload(String token) {
        String[] parts = token.split("\\.");
        String payload = parts[1];
        char c = payload.charAt(TAMPER_INDEX);
        char replacement = c == 'a' ? 'b' : 'a';
        parts[1] = payload.substring(0, TAMPER_INDEX) + replacement + payload.substring(TAMPER_INDEX + 1);
        return parts[0] + "." + parts[1] + "." + parts[2];
    }
}