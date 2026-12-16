package com.estudo.gateway.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Helpers da tradus REST: leitura do corpo JSON e escrita da resposta JSON.
 * Usado pelos adapters REST->gRPC (Fase 4 / Task 01).
 */
@Component
public class RestSupport {

    private final ObjectMapper objectMapper;

    public RestSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Corpo JSON da request (ausente/vazio -> objeto vazio). */
    public Mono<JsonNode> jsonBody(ServerWebExchange exchange) {
        return DataBufferUtils.join(exchange.getRequest().getBody())
                .flatMap(buffer -> {
                    try {
                        return Mono.just(objectMapper.readTree(buffer.asInputStream()));
                    } catch (Exception e) {
                        return Mono.error(new IllegalArgumentException("corpo JSON invalido: " + e.getMessage()));
                    }
                })
                .defaultIfEmpty(objectMapper.createObjectNode());
    }

    /** Resposta JSON com o status dado. */
    public Mono<Void> writeJson(ServerWebExchange exchange, HttpStatus status, Object body) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(body);
            DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
            return exchange.getResponse().writeWith(Mono.just(buffer));
        } catch (JsonProcessingException e) {
            return exchange.getResponse().writeWith(Mono.just(
                    exchange.getResponse().bufferFactory().wrap(e.getMessage().getBytes())));
        }
    }
}