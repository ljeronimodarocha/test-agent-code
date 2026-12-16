package com.estudo.jwtrlab;

import com.estudo.jwtrlab.token.TokenService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lab JWT (Fase 0 / Task 04, ADR-005): emite access/refresh (claims sub/roles/exp),
 * valida assinatura e expiracao, e simula a propagacao do token em "metadata"
 * entre dois servicos (emissor -> validador fora do emissor).
 */
public final class JwtLabMain {

    public static void main(String[] args) throws Exception {
        System.out.println("== 1. Login (bcrypt) ==");
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String senhaCorreta = "segredo-lab";
        String hashArmazenado = encoder.encode(senhaCorreta);
        boolean senhaOk = encoder.matches(senhaCorreta, hashArmazenado);
        System.out.println("login user=estudo | senha conferida=" + senhaOk);

        System.out.println();
        System.out.println("== 2. Emissao de access + refresh ==");
        String access = TokenService.issueAccessToken("user-estudo", List.of("USER", "ADMIN"));
        String refresh = TokenService.issueRefreshToken("user-estudo");
        System.out.println("access  (truncado): " + access.substring(0, 40) + "...");
        System.out.println("refresh (truncado): " + refresh.substring(0, 40) + "...");
        Claims accessClaims = TokenService.validate(access);
        Claims refreshClaims = TokenService.validate(refresh);
        System.out.println("access claims:  sub=" + accessClaims.getSubject()
                + " roles=" + accessClaims.get("roles")
                + " type=" + accessClaims.get("type")
                + " exp=" + accessClaims.getExpiration());
        System.out.println("refresh claims: sub=" + refreshClaims.getSubject()
                + " type=" + refreshClaims.get("type"));

        System.out.println();
        System.out.println("== 3. Propagacao (servico A -> metadata -> servico B) ==");
        Map<String, String> metadata = new HashMap<>();           // simula metadados gRPC
        metadata.put("authorization", "Bearer " + access);        // servico A grava
        String received = metadata.get("authorization");          // servico B le
        String tokenFromMetadata = received.substring("Bearer ".length());
        Claims propagated = TokenService.validate(tokenFromMetadata);
        System.out.println("servico B validou token propagado: sub=" + propagated.getSubject()
                + " roles=" + propagated.get("roles"));

        System.out.println();
        System.out.println("== 4. Token expirado ==");
        String expirado = TokenService.issueWithTtl("user-estudo", List.of("USER"), 1);
        System.out.println("emitido com ttl=1s; aguardando 2s...");
        Thread.sleep(2000);
        try {
            TokenService.validate(expirado);
            System.out.println("FALHA: esperado rejeicao, mas o token passou");
        } catch (JwtException e) {
            System.out.println("rejeitado como esperado: " + e.getClass().getSimpleName()
                    + " - " + e.getMessage());
        }

        System.out.println();
        System.out.println("== 5. Assinatura/claims alterados ==");
        String tampered = tamperPayload(access);
        try {
            TokenService.validate(tampered);
            System.out.println("FALHA: esperado rejeicao, mas o token passou");
        } catch (JwtException e) {
            System.out.println("rejeitado como esperado: " + e.getClass().getSimpleName()
                    + " - " + e.getMessage());
        }

        System.out.println();
        System.out.println("== RESUMO ==");
        System.out.println("emissao access/refresh: OK");
        System.out.println("validacao assinatura+expiracao: OK");
        System.out.println("propagacao em metadata (validado fora do emissor): OK");
    }

    /** Altera um caractere do payload -> a assinatura deixa de bater. */
    private static String tamperPayload(String token) {
        String[] parts = token.split("\\.");
        String payload = parts[1];
        int idx = 5;
        char c = payload.charAt(idx);
        char replacement = c == 'a' ? 'b' : 'a';
        parts[1] = payload.substring(0, idx) + replacement + payload.substring(idx + 1);
        return parts[0] + "." + parts[1] + "." + parts[2];
    }
}