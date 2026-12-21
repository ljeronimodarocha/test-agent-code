package com.estudo.gateway.adapter;

import com.estudo.cart.grpc.CartProto.GetCartRequest;
import com.estudo.cart.grpc.CartServiceGrpc;
import com.estudo.gateway.config.GrpcClientConfig;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.support.RestSupport;
import com.estudo.order.grpc.OrderProto.CreateOrderRequest;
import com.estudo.order.grpc.OrderProto.GetOrderRequest;
import com.estudo.order.grpc.OrderProto.ListAllOrdersRequest;
import com.estudo.order.grpc.OrderProto.ListOrdersRequest;
import com.estudo.order.grpc.OrderProto.Order;
import com.estudo.order.grpc.OrderServiceGrpc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Tradus REST->gRPC do order-service (Fase 4 / Task 01): POST /orders/checkout
 * orquestra a interface (cart GetCart -> CreateOrder com a saga rodando no
 * order-service, ADR-006 -> limpa carrinho se CONFIRMED), espelhando o
 * OrderService do monolito. GET /orders e GET /orders/{id} viram ListOrders/
 * GetOrder. O userId vem do Bearer token. Deadline: 2s nas leituras e 4s no
 * CreateOrder (a saga faz ReserveStock + Charge).
 */
@Component
public class OrderAdapter extends AbstractRestAdapter {

    private static final Logger log = LoggerFactory.getLogger(OrderAdapter.class);

    private final CartServiceGrpc.CartServiceBlockingStub cartStub;
    private final OrderServiceGrpc.OrderServiceBlockingStub orderStub;

    public OrderAdapter(RestSupport support, TokenService tokenService,
                        CartServiceGrpc.CartServiceBlockingStub cartStub,
                        OrderServiceGrpc.OrderServiceBlockingStub orderStub) {
        super(support, tokenService);
        this.cartStub = cartStub;
        this.orderStub = orderStub;
    }

    @Override
    public Map<String, Function<ServerWebExchange, Mono<Void>>> handlers() {
        return Map.of(
                "orders-checkout", this::checkout,
                "orders-list", this::list,
                "orders-get", this::get,
                "admin-orders", this::listAll);
    }

    private Mono<Void> checkout(ServerWebExchange exchange) {
        long userId = userId(exchange);
        return grpcCall(() -> propagate(cartStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .getCart(GetCartRequest.newBuilder().setUserId(userId).build()).getCart())
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(cart -> {
                    if (cart.getItemsList().isEmpty()) {
                        return Mono.error(new IllegalArgumentException(
                                "carrinho vazio: nada para fazer checkout"));
                    }
                    CreateOrderRequest.Builder create = CreateOrderRequest.newBuilder().setUserId(userId);
                    cart.getItemsList().forEach(item -> create.addItems(toOrderItem(item)));
                    return grpcCall(() -> propagate(orderStub
                            .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS + 2, TimeUnit.SECONDS),
                            exchange)
                            .createOrder(create.build()).getOrder())
                            .subscribeOn(Schedulers.boundedElastic())
                            .flatMap(order -> {
                                if (!"CONFIRMED".equals(order.getStatus())) {
                                    return Mono.error(new IllegalStateException(
                                            "saga falhou: pedido " + order.getId() + " ficou em "
                                                    + order.getStatus() + " (carrinho preservado)"));
                                }
                                return grpcCall(() -> propagate(cartStub
                                        .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS),
                                        exchange)
                                        .clearCart(com.estudo.cart.grpc.CartProto.ClearCartRequest
                                                .newBuilder().setUserId(userId).build()))
                                        .subscribeOn(Schedulers.boundedElastic())
                                        // Fase 11 / task 05: clearCart pos-CONFIRMED e
                                        // best-effort — o pedido ja existe e esta
                                        // CONFIRMED (saga concluida). Se o cart-service
                                        // nao limpar (fora do ar / timeout), logamos e
                                        // devolvemos sucesso em vez de propagar o erro
                                        // como falha do checkout. Menor mudança vs
                                        // idempotency-key no CreateOrder (motivo nas
                                        // notas da task).
                                        .onErrorResume(err -> {
                                            log.warn("clearCart best-effort falhou apos CONFIRMED (pedido {}): {}",
                                                    order.getId(), err.getMessage());
                                            return Mono.empty();
                                        })
                                        .then(support.writeJson(exchange, HttpStatus.OK, toView(order)));
                            });
                });
    }

    private Mono<Void> list(ServerWebExchange exchange) {
        long userId = userId(exchange);
        return grpcCall(() -> propagate(orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .listOrders(ListOrdersRequest.newBuilder().setUserId(userId).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        response.getOrdersList().stream().map(this::toView).toList()));
    }

    private Mono<Void> get(ServerWebExchange exchange) {
        long orderId = lastPathSegmentLong(exchange);
        return grpcCall(() -> propagate(orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .getOrder(GetOrderRequest.newBuilder().setOrderId(orderId).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK, toView(response.getOrder())));
    }

    /** GET /admin/orders (Fase 9 / task 01): ListAllOrders — todos os pedidos. */
    private Mono<Void> listAll(ServerWebExchange exchange) {
        return grpcCall(() -> propagate(orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .listAllOrders(ListAllOrdersRequest.newBuilder().build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        response.getOrdersList().stream().map(this::toView).toList()));
    }

    private com.estudo.order.grpc.OrderProto.OrderItem toOrderItem(
            com.estudo.cart.grpc.CartProto.CartItem item) {
        return com.estudo.order.grpc.OrderProto.OrderItem.newBuilder()
                .setProductId(item.getProductId())
                .setName(item.getName())
                .setQuantity(item.getQuantity())
                .setUnitPrice(item.getUnitPrice())
                .build();
    }

    private Map<String, Object> toView(Order order) {
        List<Map<String, Object>> items = order.getItemsList().stream()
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
        view.put("id", order.getId());
        view.put("userId", order.getUserId());
        view.put("status", order.getStatus());
        view.put("createdAt", Instant.parse(order.getCreatedAt()));
        view.put("items", items);
        view.put("total", BigDecimal.valueOf(order.getTotal()));
        return view;
    }
}