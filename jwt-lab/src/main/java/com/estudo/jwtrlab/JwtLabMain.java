package com.estudo.jwtrlab;

import com.estudo.jwtrlab.scenarios.LabScenarios;
import com.estudo.jwtrlab.scenarios.LabScenarios.ScenarioResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Runner do lab JWT (Fase 7 / Task 02): executa os 5 cenarios
 * ({@link LabScenarios}), imprime os resultados e o RESUMO, e sai com exit
 * code != 0 se algum cenario falhar. A logica de verificacao fica nos
 * cenarios (LabScenarios); os prints ficam aqui — os testes (Task 04)
 * reutilizam os mesmos metodos de LabScenarios.
 */
public final class JwtLabMain {

    public static void main(String[] args) {
        List<ScenarioResult> resultados = new ArrayList<>();
        resultados.add(LabScenarios.loginBcrypt());
        resultados.add(LabScenarios.emissaoAccessRefresh());
        resultados.add(LabScenarios.propagacaoMetadata());
        resultados.add(LabScenarios.tokenExpirado());
        resultados.add(LabScenarios.assinaturaAdulterada());

        int i = 1;
        for (ScenarioResult r : resultados) {
            System.out.println("== " + i + ". " + r.nome() + " ==");
            System.out.println(r.detalhe());
            System.out.println();
            i++;
        }

        boolean todosOk = resultados.stream().allMatch(ScenarioResult::passou);

        System.out.println("== RESUMO ==");
        System.out.println("emissao access/refresh: " + ok(resultados.get(1)));
        System.out.println("validacao assinatura+expiracao: "
                + (resultados.get(3).passou() && resultados.get(4).passou() ? "OK" : "FALHA"));
        System.out.println("propagacao em metadata (validado fora do emissor): " + ok(resultados.get(2)));

        if (!todosOk) {
            System.exit(1);
        }
    }

    private static String ok(ScenarioResult r) {
        return r.passou() ? "OK" : "FALHA";
    }
}