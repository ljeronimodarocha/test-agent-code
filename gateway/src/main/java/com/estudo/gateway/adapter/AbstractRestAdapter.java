package com.estudo.gateway.adapter;

import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.security.UnauthorizedException;
import com.estudo.gateway.support.RestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.function.Function;

/**
 * Base dos adapters: extracao do userId do Bearer token (rotas protegidas) e
 * leitura de campos obrigatorios do corpo JSON.
 */
public abstract class AbstractRestAdapter implements RestGrpcAdapter {

    protected final RestSupport support;
    protected final TokenService tokenService;

    protected AbstractRestAdapter(RestSupport support, TokenService tokenService) {
        this.support = support;
        this.tokenService = tokenService;
    }

    @Override
    public abstract Map<String, Function<ServerWebExchange, Mono<Void>>> handlers();

    /** userId do token nas rotas protegidas; lanca UnauthorizedException sem Bearer. */
    protected long userId(ServerWebExchange exchange) {
        String header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Authorization Bearer obrigatorio");
        }
        Claims claims = tokenService.verify(header.substring(7));
        return tokenService.userId(claims);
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