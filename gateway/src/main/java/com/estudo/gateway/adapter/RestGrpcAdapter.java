package com.estudo.gateway.adapter;

import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.function.Function;

/**
 * Adapter de tradus REST->gRPC por servico (Fase 4 / Task 01). Cada adapter
 * registra seus "routeNames" (consumidos pelo GrpcBridge) com a chamada gRPC
 * correspondente: le a request REST, faz a chamada gRPC (com deadline) e
 * converte a resposta de volta para JSON.
 */
public interface RestGrpcAdapter {

    Map<String, Function<ServerWebExchange, Mono<Void>>> handlers();
}