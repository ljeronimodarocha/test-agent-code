package com.estudo.gateway.adapter;

import com.estudo.gateway.security.BearerCredentials;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.security.UnauthorizedException;
import com.estudo.gateway.support.RestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.AbstractStub;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;

/**
 * Base dos adapters: extracao do userId do Bearer token (rotas protegidas),
 * propagacao do token nos metadados gRPC (ADR-005 / Fase 4 Task 02) e
 * leitura de campos obrigatorios do corpo JSON.
 */
public abstract class AbstractRestAdapter implements RestGrpcAdapter {

    protected final RestSupport support;
    protected final TokenService tokenService;

    private static final Logger log = LoggerFactory.getLogger(AbstractRestAdapter.class);

    /** Numero de retentativas alem da chamada inicial (total de 3 tentativas,
     *  alinhado com os GrpcRetry dos servicos order/cart — Fase 5 / Task 02).
     *  Atencao: o maxAttempts do reactor conta as RETENTATIVAS (nao o total). */
    private static final long RETRY_MAX_RETRIES = 2;
    private static final long RETRY_BASE_BACKOFF_MS = 200;

    protected AbstractRestAdapter(RestSupport support, TokenService tokenService) {
        this.support = support;
        this.tokenService = tokenService;
    }

    /**
     * Chamada gRPC bloqueante com retry + backoff exponencial (Fase 5 /
     * Task 02, ADR-002). Regras:
     *
     * - Retenta SOMENTE em UNAVAILABLE: falha de transporte em que a chamada
     *   nao foi processada pelo servidor — seguro inclusive para operacoes
     *   mutantes (criar pedido, adicionar ao carrinho, etc.).
     * - NAO retenta em DEADLINE_EXCEEDED (o servidor pode ter processado a
     *   chamada — estouro de tempo, nao de transporte); o codigo propagate
     *   para o mapeamento central do GrpcBridge (UNAVAILABLE/DEADLINE_EXCEEDED
     *   -> 503, INVALID_ARGUMENT -> 400, NOT_FOUND -> 404, etc.).
     * - Backoff exponencial com jitter: 200ms -> 400ms (3 tentativas no total).
     */
    protected <T> Mono<T> grpcCall(Callable<T> call) {
        // Fase 6 / Task 03: captura o contexto de trace (OTel, thread-local) no
        // ponto de montagem e o restaura no thread de execucao (boundedElastic).
        // Sem isto, a troca de thread perderia o contexto e o TraceClientInterceptor
        // nao injetaria o traceparent — o trace nao cruzaria a borda gateway->servico.
        Context captured = Context.current();
        return Mono.fromCallable(() -> {
            try (Scope ignored = captured.makeCurrent()) {
                return call.call();
            }
        })
                .subscribeOn(Schedulers.boundedElastic())
                .retryWhen(Retry.backoff(RETRY_MAX_RETRIES, Duration.ofMillis(RETRY_BASE_BACKOFF_MS))
                        .jitter(0.5)
                        .filter(AbstractRestAdapter::retryable)
                        .doBeforeRetry(signal -> log.warn(
                                "chamada gRPC falhou ({}); tentativa {} de {} — retry com backoff",
                                codeOf(signal.failure()), signal.totalRetries() + 1, RETRY_MAX_RETRIES + 1))
                        // Esgotadas as retentativas: propaga a falha original
                        // (StatusRuntimeException) para o mapeamento central do
                        // GrpcBridge (UNAVAILABLE -> 503), em vez do wrapper
                        // "Retries exhausted" do reactor.
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()));
    }

    private static boolean retryable(Throwable error) {
        return error instanceof StatusRuntimeException grpc
                && grpc.getStatus().getCode() == Status.Code.UNAVAILABLE;
    }

    private static String codeOf(Throwable error) {
        return error instanceof StatusRuntimeException grpc
                ? String.valueOf(grpc.getStatus().getCode())
                : error.getClass().getSimpleName();
    }

    @Override
    public abstract Map<String, Function<ServerWebExchange, Mono<Void>>> handlers();

    /** userId do token nas rotas protegidas; lanca UnauthorizedException sem Bearer. */
    protected long userId(ServerWebExchange exchange) {
        String header = bearerHeader(exchange);
        if (header == null || !header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Authorization Bearer obrigatorio");
        }
        try {
            Claims claims = tokenService.verify(header.substring(7));
            return tokenService.userId(claims);
        } catch (JwtException e) {
            throw new UnauthorizedException("token invalido ou expirado");
        }
    }

    /** Valor cru do header Authorization (ou null em rotas publicas). */
    protected String bearerHeader(ServerWebExchange exchange) {
        return exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    }

    /**
     * Propaga o Bearer token nos metadados gRPC da chamada (ADR-005): anexa
     * CallCredentials com o metadata 'authorization' ao stub. Rotas publicas
     * (sem token) propagam metadata vazia.
     */
    protected <S extends AbstractStub<S>> S propagate(S stub, ServerWebExchange exchange) {
        return stub.withCallCredentials(new BearerCredentials(bearerHeader(exchange)));
    }

    /** Campo de texto obrigatorio do corpo JSON. */
    protected String requiredText(JsonNode body, String field) {
        String value = body.path(field).asText(null);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " obrigatorio");
        }
        return value;
    }

    /** Campo numerico obrigatorio do corpo JSON. */
    protected double requiredNumber(JsonNode body, String field) {
        JsonNode node = body.path(field);
        if (node.isMissingNode() || node.isNull()) {
            throw new IllegalArgumentException(field + " obrigatorio");
        }
        return node.asDouble();
    }

    /** Ultimo segmento numerico do path (ex.: /products/3, /cart/items/3, /orders/3). */
    protected long lastPathSegmentLong(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().value();
        String[] parts = path.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (!parts[i].isEmpty()) {
                try {
                    return Long.parseLong(parts[i]);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("identificador invalido: " + parts[i]);
                }
            }
        }
        throw new IllegalArgumentException("identificador ausente no path");
    }
}