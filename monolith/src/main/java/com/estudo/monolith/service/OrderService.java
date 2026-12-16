package com.estudo.monolith.service;

import com.estudo.monolith.grpc.GrpcClientConfig;
import com.estudo.order.grpc.OrderProto;
import com.estudo.order.grpc.OrderProto.CancelOrderRequest;
import com.estudo.order.grpc.OrderProto.CreateOrderRequest;
import com.estudo.order.grpc.OrderProto.GetOrderRequest;
import com.estudo.order.grpc.OrderProto.ListOrdersRequest;
import com.estudo.order.grpc.OrderProto.Order;
import com.estudo.order.grpc.OrderServiceGrpc;
import io.grpc.StatusRuntimeException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Pedidos do monolito apos a extracao (Fase 3 / Tasks 02-04): pedidos vivem no
 * order-service e a saga (ReserveStock + Charge + compensacao) e orquestrada
 * LA no order-service (ADR-006). O monolito so orquestra a interface:
 * carrinho -> CreateOrder (saga) -> notificacao local -> limpa carrinho.
 */
@Service
public class OrderService {

    public record ItemView(long productId, String name, int quantity, BigDecimal unitPrice) {
    }

    public record OrderView(long id, long userId, String status, Instant createdAt,
                            List<ItemView> items, BigDecimal total) {
    }

    private final OrderServiceGrpc.OrderServiceBlockingStub orderStub;
    private final CartService cartService;
    private final NotificationService notificationService;

    public OrderService(OrderServiceGrpc.OrderServiceBlockingStub orderStub,
                        CartService cartService, NotificationService notificationService) {
        this.orderStub = orderStub;
        this.cartService = cartService;
        this.notificationService = notificationService;
    }

    /**
     * Checkout transitional: carrinho via cart-service (gRPC) -> CreateOrder
     * (a saga roda no order-service: ReserveStock + Charge, confirmed/cancelled
     * + eventos RabbitMQ). Se confirmado: notificacao local + limpa carrinho.
     */
    public OrderView checkout(long userId) {
        var cart = cartService.get(userId);
        if (cart.items().isEmpty()) {
            throw new IllegalArgumentException("carrinho vazio: nada para fazer checkout");
        }

        CreateOrderRequest.Builder create = CreateOrderRequest.newBuilder().setUserId(userId);
        for (var item : cart.items()) {
            create.addItems(toItemProto(item));
        }
        OrderView order = toView(call(() -> orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS + 2, TimeUnit.SECONDS)
                .createOrder(create.build()).getOrder()));

        if (!"CONFIRMED".equals(order.status())) {
            throw new IllegalStateException("saga falhou: pedido " + order.id()
                    + " ficou em " + order.status() + " (carrinho preservado)");
        }

        notificationService.notifyOrderConfirmed(order.id(), order.userId(), order.total());
        cartService.clear(userId);
        return order;
    }

    public OrderView get(long orderId) {
        return toView(call(() -> orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                .getOrder(GetOrderRequest.newBuilder().setOrderId(orderId).build()).getOrder()));
    }

    public List<OrderView> listByUser(long userId) {
        return call(() -> orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                .listOrders(ListOrdersRequest.newBuilder().setUserId(userId).build()))
                .getOrdersList().stream()
                .map(this::toView)
                .toList();
    }

    /** Cancela um pedido pendente (uso direto; a saga cancela sozinha). */
    public OrderView cancel(long orderId) {
        return toView(call(() -> orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                .cancelOrder(CancelOrderRequest.newBuilder().setOrderId(orderId).build()).getOrder()));
    }

    private OrderProto.OrderItem toItemProto(CartService.ItemView item) {
        return OrderProto.OrderItem.newBuilder()
                .setProductId(item.productId())
                .setName(item.name())
                .setQuantity(item.quantity())
                .setUnitPrice(item.unitPrice().doubleValue())
                .build();
    }

    private <T> T call(java.util.function.Supplier<T> invocation) {
        try {
            return invocation.get();
        } catch (StatusRuntimeException e) {
            throw new IllegalStateException(
                    "order-service falhou: " + e.getStatus().getCode() + " " + e.getStatus().getDescription());
        }
    }

    private OrderView toView(Order order) {
        List<ItemView> items = order.getItemsList().stream()
                .map(i -> new ItemView(i.getProductId(), i.getName(), i.getQuantity(),
                        BigDecimal.valueOf(i.getUnitPrice())))
                .toList();
        return new OrderView(order.getId(), order.getUserId(), order.getStatus(),
                Instant.parse(order.getCreatedAt()), items, BigDecimal.valueOf(order.getTotal()));
    }
}