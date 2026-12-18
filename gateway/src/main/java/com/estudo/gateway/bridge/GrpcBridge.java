package com.estudo.gateway.bridge;

import com.estudo.gateway.adapter.RestGrpcAdapter;
import com.estudo.gateway.security.ForbiddenException;
import com.estudo.gateway.security.RoutePolicies;
import com.estudo.gateway.security.RoutePolicy;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.security.UnauthorizedException;
import com.estudo.gateway.support.RestSupport;
import io.grpc.StatusRuntimeException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import org.springframework.web.server.ServerWebExchange;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Tradutor REST->gRPC central (Fase 4 / Task 01): cada rota do gateway
 * referencia um "routeName" daqui; o handler do adapter faz a chamada gRPC e
 * converte a resposta de volta para REST. Erros sao mapeados centralmente
 * (401/400/404/409/503/500), espelhando o ApiExceptionHandler do monolito.
 * O filter short-circuita o chain: a resposta sai direto do handler.
 *
 * Fase 4 / Task 02 (ADR-005): antes de rotear, o JWT recebido eh validado
 * (assinatura + expiracao); token ausente/invalido em rota protegida vira
 * 401. O token validado eh propagado nos metadados gRPC pelos adapters
 * (BearerCredentials).
 *
 * Fase 4 / Task 03 (autorizacao por rotas): a politica de cada rota
 * (RoutePolicies) eh aplicada aqui no centro — AUTHENTICATED exige token
 * (401 sem ele), ADMIN exige role ADMIN no token (403 se insuficiente).
 */
@Component
public class GrpcBridge {

    private static final Logger log = LoggerFactory.getLogger(GrpcBridge.class);

    private final Map<String, Function<ServerWebExchange, Mono<Void>>> registry;
    private final RestSupport support;
    private final TokenService tokenService;
    private final RoutePolicies policies;

    public GrpcBridge(List<RestGrpcAdapter> adapters, RestSupport support, TokenService tokenService,
                      RoutePolicies policies) {
        this.support = support;
        this.tokenService = tokenService;
        this.policies = policies;
        Map<String, Function<ServerWebExchange, Mono<Void>>> map = new HashMap<>();
        for (RestGrpcAdapter adapter : adapters) {
            map.putAll(adapter.handlers());
        }
        this.registry = Map.copyOf(map);
    }

    /** GatewayFilter para uma rota: short-circuita o chain com a tradus completa. */
    public GatewayFilter bridge(String routeName) {
        Function<ServerWebExchange, Mono<Void>> handler = registry.get(routeName);
        if (handler == null) {
            throw new IllegalStateException("rota sem tradutor registrado: " + routeName);
        }
        // fromCallable + flatMap: captura tambem excessoes sincronas lancadas
        // pelo handler (ex.: UnauthorizedException em userId()) antes do Mono.
        // Fase 5 / Task 01: requestId no MDC — log estruturado com contexto.
        return (exchange, chain) -> Mono.fromCallable(() -> {
            MDC.put("requestId", UUID.randomUUID().toString());
            try {
                Claims claims = validateBearer(exchange);
                enforcePolicy(routeName, claims);
                log.info("roteando rota {} ({} {})", routeName,
                        exchange.getRequest().getMethod(), exchange.getRequest().getPath().value());
                return handler.apply(exchange);
            } finally {
                MDC.clear();
            }
        })
                .flatMap(mono -> mono)
                .onErrorResume(error -> support.writeJson(exchange, statusOf(error), errorBody(error)));
    }

    /**
     * Valida o JWT antes de rotear (Task 02 / ADR-005): se o request carrega
     * um header Authorization, ele precisa ser um Bearer valido
     * (assinatura + expiracao). Sem header devolve null — a exigencia por
     * rota (Task 03) e decidida em enforcePolicy.
     */
    private Claims validateBearer(ServerWebExchange exchange) {
        String header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            return null;
        }
        if (!header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Authorization deve ser Bearer");
        }
        try {
            return tokenService.verify(header.substring(7));
        } catch (JwtException e) {
            throw new UnauthorizedException("token invalido ou expirado");
        }
    }

    /**
     * Autorizacao por rota (Task 03): PUBLIC segue sem exigencias (token
     * invalido ja foi rejeitado acima); AUTHENTICATED exige token; ADMIN exige
     * role ADMIN (claim 'role' emitido pelo auth-service).
     */
    private void enforcePolicy(String routeName, Claims claims) {
        RoutePolicy policy = policies.of(routeName);
        if (policy == RoutePolicy.PUBLIC) {
            return;
        }
        if (claims == null) {
            throw new UnauthorizedException("Authorization Bearer obrigatorio");
        }
        if (policy == RoutePolicy.ADMIN && !"ADMIN".equals(claims.get("role", String.class))) {
            throw new ForbiddenException("role ADMIN necessario para esta rota");
        }
    }

    private HttpStatus statusOf(Throwable error) {
        if (error instanceof UnauthorizedException) {
            return HttpStatus.UNAUTHORIZED;
        }
        if (error instanceof ForbiddenException) {
            return HttpStatus.FORBIDDEN;
        }
        if (error instanceof IllegalArgumentException) {
            return HttpStatus.BAD_REQUEST;
        }
        if (error instanceof StatusRuntimeException grpc) {
            return switch (grpc.getStatus().getCode()) {
                case NOT_FOUND -> HttpStatus.NOT_FOUND;
                case INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST;
                case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
                case ALREADY_EXISTS -> HttpStatus.CONFLICT;
                // Fase 10 / Task 04: FAILED_PRECONDITION = estado invalido / regra
                // de negocio violada (ex.: carrinho vazio no checkout, estoque
                // insuficiente, refund de pagamento nao aprovado) -> 422, nao 500.
                case FAILED_PRECONDITION -> HttpStatus.UNPROCESSABLE_ENTITY;
                case UNAVAILABLE, DEADLINE_EXCEEDED -> HttpStatus.SERVICE_UNAVAILABLE;
                default -> HttpStatus.INTERNAL_SERVER_ERROR;
            };
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private Map<String, String> errorBody(Throwable error) {
        if (error instanceof StatusRuntimeException grpc) {
            // Fase 10 / Task 04: FAILED_PRECONDITION nao e "servico interno
            // falhou" — a description ja e o motivo de dominio (ex.: "estoque
            // insuficiente"); devolve ela direto para a UI exibir.
            if (grpc.getStatus().getCode() == io.grpc.Status.Code.FAILED_PRECONDITION) {
                String description = grpc.getStatus().getDescription();
                return Map.of("error", description == null ? "estado invalido" : description);
            }
            return Map.of("error", "servico interno falhou: " + grpc.getStatus().getCode()
                    + " " + grpc.getStatus().getDescription());
        }
        String message = error.getMessage() == null ? "erro interno" : error.getMessage();
        return Map.of("error", message);
    }
}