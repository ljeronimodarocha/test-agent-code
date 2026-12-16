package com.estudo.monolith.service;

import com.estudo.monolith.grpc.GrpcClientConfig;
import com.estudo.order.grpc.OrderProto;
import com.estudo.order.grpc.OrderProto.CancelOrderRequest;
import com.estudo.order.grpc.OrderProto.ConfirmOrderRequest;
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
 * Pedidos do monolito apos a extracao (Fase 3 / Tasks 02-03): pedidos vivem no
 * order-service e a cobranca no payment-service (ambos via gRPC). O checkout
 * transitional ainda notifica localmente (task 05); a saga orquestrada no
 * order-service chega na task 04.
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
    private final PaymentService paymentService;
    private final NotificationService notificationService;

    public OrderService(OrderServiceGrpc.OrderServiceBlockingStub orderStub,
                        CartService cartService, PaymentService paymentService,
                        NotificationService notificationService) {
        this.orderStub = orderStub;
        this.cartService = cartService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
    }

    /**
     * Checkout transitional: carrinho via cart-service (gRPC) -> CreateOrder
     * (pending + order.created no RabbitMQ) -> cobranca no payment-service
     * (gRPC, idempotencia) -> ConfirmOrder (order.confirmed) -> notificacao
     * local -> limpa o carrinho (gRPC).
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
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                .createOrder(create.build()).getOrder()));

        var charge = paymentService.charge(order.id(), order.total());
        if (!"APPROVED".equals(charge.status())) {
            // Gateway simulado falhou: pedido permanece PENDING (compensacao/cancel
            // entra na saga da task 04). Idempotency key permite retry sem duplicar.
            throw new IllegalStateException("pagamento falhou (" + charge.status()
                    + "): pedido " + order.id() + " permanece pendente");
        }
        long orderId = order.id();
        order = toView(call(() -> orderStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                .confirmOrder(ConfirmOrderRequest.newBuilder().setOrderId(orderId).build()).getOrder()));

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

    /** Cancela um pedido pendente (usado no fluxo de erro/compensacao). */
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