package com.estudo.jwtrlab.scenarios;

import com.estudo.jwtrlab.scenarios.LabScenarios.ScenarioResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes JUnit dos 5 cenarios do lab JWT (Fase 7 / Task 04). Reutiliza os
 * metodos de {@link LabScenarios} (sem duplicar a logica dos cenarios) e
 * verifica o COMPORTAMENTO: claims esperados na emissao/validacao/propagacao
 * e rejeicao (JwtException) no token expirado e no payload adulterado. O demo
 * (JwtLabMain) continua como runner didatico; os testes sao a fonte da verdade
 * da verificacao.
 */
class LabScenariosTest {

    @Test
    void loginBcryptConfereSenhaDeExemplo() {
        ScenarioResult r = LabScenarios.loginBcrypt();
        assertTrue(r.passou(), "bcrypt deve conferir a senha de exemplo");
        assertTrue(r.detalhe().contains("senha conferida=true"),
                "a senha de exemplo deve ser conferida pelo bcrypt");
    }

    @Test
    void emissaoAccessRefreshComClaimsCorretos() {
        ScenarioResult r = LabScenarios.emissaoAccessRefresh();
        assertTrue(r.passou(), "access e refresh devem ser emitidos e validados");
        String d = r.detalhe();
        assertTrue(d.contains("sub=" + LabScenarios.EXAMPLE_USER), "claim sub esperado");
        assertTrue(d.contains("type=access"), "claim type=access no access token");
        assertTrue(d.contains("type=refresh"), "claim type=refresh no refresh token");
        assertTrue(d.contains("roles=[USER, ADMIN]"), "claim roles esperado");
    }

    @Test
    void propagacaoMetadataValidadaForaDoEmissor() {
        ScenarioResult r = LabScenarios.propagacaoMetadata();
        assertTrue(r.passou(), "token propagado em metadata deve ser validado fora do emissor");
        assertTrue(r.detalhe().contains("sub=" + LabScenarios.EXAMPLE_USER),
                "o token propagado deve manter o sub do emissor");
    }

    @Test
    void tokenExpiradoEhRejeitado() {
        ScenarioResult r = LabScenarios.tokenExpirado();
        assertTrue(r.passou(), "token com TTL vencido deve ser rejeitado");
        assertTrue(r.detalhe().contains("ExpiredJwtException"),
                "a rejeicao deve ser por expiracao (ExpiredJwtException)");
    }

    @Test
    void payloadAdulteradoEhRejeitado() {
        ScenarioResult r = LabScenarios.assinaturaAdulterada();
        assertTrue(r.passou(), "payload adulterado deve ser rejeitado");
        assertTrue(r.detalhe().contains("SignatureException"),
                "a rejeicao deve ser por assinatura (SignatureException)");
    }
}