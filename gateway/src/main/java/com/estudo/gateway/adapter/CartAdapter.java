package com.estudo.gateway.adapter;

import com.estudo.cart.grpc.CartProto.AddItemRequest;
import com.estudo.cart.grpc.CartProto.Cart;
import com.estudo.cart.grpc.CartProto.ClearCartRequest;
import com.estudo.cart.grpc.CartProto.GetCartRequest;
import com.estudo.cart.grpc.CartProto.RemoveItemRequest;
import com.estudo.cart.grpc.CartServiceGrpc;
import com.estudo.gateway.config.GrpcClientConfig;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.support.RestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Tradus REST->gRPC do cart-service (Fase 4 / Task 01): GET /cart, POST
 * /cart/items, DELETE /cart/items/{id} e DELETE /cart viram chamadas gRPC
 * (GetCart/AddItem/RemoveItem/ClearCart, deadline 2s). O userId vem do Bearer
 * token (rotas protegidas). A resposta volta como JSON, espelhando o
 * CartController do monolito.
 */
@Component
public class CartAdapter extends AbstractRestAdapter {

    private final CartServiceGrpc.CartServiceBlockingStub cartStub;

    public CartAdapter(RestSupport support, TokenService tokenService,
                       CartServiceGrpc.CartServiceBlockingStub cartStub) {
        super(support, tokenService);
        this.cartStub = cartStub;
    }

    @Override
    public Map<String, Function<ServerWebExchange, Mono<Void>>> handlers() {
        return Map.of(
                "cart-get", this::get,
                "cart-add", this::add,
                "cart-remove", this::remove,
                "cart-clear", this::clear);
    }

    private Mono<Void> get(ServerWebExchange exchange) {
        long userId = userId(exchange);
        return Mono.fromCallable(() -> propagate(cartStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .getCart(GetCartRequest.newBuilder().setUserId(userId).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        toView(response.getCart())));
    }

    private Mono<Void> add(ServerWebExchange exchange) {
        long userId = userId(exchange);
        return support.jsonBody(exchange).flatMap(body -> {
            AddItemRequest.Builder request = AddItemRequest.newBuilder()
                    .setUserId(userId)
                    .setProductId((long) requiredNumber(body, "productId"))
                    .setQuantity((int) requiredNumber(body, "quantity"));
            return Mono.fromCallable(() -> propagate(cartStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                    .addItem(request.build()))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                            toView(response.getCart())));
        });
    }

    private Mono<Void> remove(ServerWebExchange exchange) {
        long userId = userId(exchange);
        long productId = lastPathSegmentLong(exchange);
        return Mono.fromCallable(() -> propagate(cartStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .removeItem(RemoveItemRequest.newBuilder()
                        .setUserId(userId).setProductId(productId).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        toView(response.getCart())));
    }

    private Mono<Void> clear(ServerWebExchange exchange) {
        long userId = userId(exchange);
        return Mono.fromCallable(() -> propagate(cartStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .clearCart(ClearCartRequest.newBuilder().setUserId(userId).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        toView(response.getCart())));
    }

    private Map<String, Object> toView(Cart cart) {
        List<Map<String, Object>> items = cart.getItemsList().stream()
                .map(i -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("productId", i.getProductId());
                    item.put("name", i.getName());
                    item.put("quantity", i.getQuantity());
                    item.put("unitPrice", BigDecimal.valueOf(i.getUnitPrice()));
                    return item;
                })
                .toList();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("cartId", cart.getCartId());
        view.put("userId", cart.getUserId());
        view.put("items", items);
        view.put("total", BigDecimal.valueOf(cart.getTotal()));
        return view;
    }
}