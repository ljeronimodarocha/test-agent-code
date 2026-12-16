package com.estudo.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import reactor.core.publisher.Hooks;

/**
 * API Gateway (Fase 4): a unica borda REST do sistema. Traduz as chamadas
 * REST externas em gRPC interno (ADR-002) e, na task 02, valida o JWT e
 * propaga o token nos metadados gRPC (ADR-005).
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        // Fase 6 / Task 03 (observabilidade): o gateway e o unico servico
        // reativo (WebFlux). Sem a propagacao automatica de contexto do
        // Reactor, o contexto OTel (thread-local) fica vazio no handler e o
        // TraceClientInterceptor nao injeta o traceparent — o trace nao cruza
        // a borda gateway->servico. Habilita a captura/restauracao automatica
        // dos thread-locals registrados (contexto OTel) atraves da cadeia
        // reativa, para as chamadas gRPC bloqueantes propagarem o trace.
        Hooks.enableAutomaticContextPropagation();
        SpringApplication.run(GatewayApplication.class, args);
    }
}