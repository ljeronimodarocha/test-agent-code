package com.estudo.order.service;

import com.estudo.catalog.grpc.CatalogProto.ReleaseStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockRequest;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.order.config.RabbitMqConfig;
import com.estudo.order.domain.Order;
import com.estudo.order.domain.OrderEvent;
import com.estudo.order.domain.OrderItem;
import com.estudo.order.events.OrderEventPublisher;
import com.estudo.order.grpc.CatalogClientConfig;
import com.estudo.order.grpc.GrpcRetry;
import com.estudo.order.grpc.PaymentClientConfig;
import com.estudo.order.repo.OrderEventRepository;
import com.estudo.order.repo.OrderItemRepository;
import com.estudo.order.repo.OrderRepository;
import com.estudo.order.security.JwtAuthInterceptor;
import com.estudo.payment.grpc.PaymentProto.ChargeRequest;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import io.grpc.CallCredentials;
import io.grpc.Metadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Regras do order-service (orquestrador da saga, ADR-006):
 * - Maquina de estados PENDING -> CONFIRMED/CANCELLED + eventos RabbitMQ.
 * - Saga checkout (task 04): ao criar pedido (pending), orquestra
 *   ReserveStock (catalog) + Charge (payment, idempotencia). Sucesso ->
 *   confirmed; falha -> compensa (libera estoque, refund se cobrado) ->
 *   cancelled. SEM transacao distribuida (cada servico tem transacao local).
 * - Fase 11 / task 03 (D-027 opcao (b)): os eventos (order.created/confirmed/
 *   cancelled) sao publicados DEPOIS do commit de cada transicao — rollback
 *   nao publica fantasma. A saga (runSaga) roda FORA da transacao DB; a
 *   transicao de cada estado eh curta (persistencia apenas).
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    public record ItemView(long productId, String name, int quantity, BigDecimal unitPrice) {
    }

    public record OrderView(long id, long userId, String status, Instant createdAt,
                            List<ItemView> items, BigDecimal total) {
    }

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEventRepository orderEventRepository;
    private final OrderEventPublisher eventPublisher;
    private final CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;
    private final PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub;
    private final TransactionTemplate transactionTemplate;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderEventRepository orderEventRepository, OrderEventPublisher eventPublisher,
                        CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub,
                        PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub,
                        TransactionTemplate transactionTemplate) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderEventRepository = orderEventRepository;
        this.eventPublisher = eventPublisher;
        this.catalogStub = catalogStub;
        this.paymentStub = paymentStub;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Propaga o Authorization recebido (metadata 'authorization', ADR-005 /
     * Fase 4 Task 02) nas chamadas internas da saga (catalog/payment). O
     * valor vem do Context posto pelo JwtAuthInterceptor — mesmo padrao do
     * lab gRPC da Fase 0 (servico A -> metadata -> servico B).
     */
    private CallCredentials propagatedAuthorization() {
        String authorization = JwtAuthInterceptor.AUTH_CONTEXT_KEY.get();
        return new CallCredentials() {
            @Override
            public void applyRequestMetadata(RequestInfo requestInfo, Executor appExecutor,
                                             MetadataApplier applier) {
                Metadata headers = new Metadata();
                if (authorization != null && !authorization.isBlank()) {
                    headers.put(JwtAuthInterceptor.AUTHORIZATION, authorization);
                }
                applier.apply(headers);
            }

            @Override
            public void thisUsesUnstableApi() {
            }
        };
    }

    /**
     * Cria pedido PENDING + publica order.created, e dispara a saga.
     * Fase 11 / task 03 (D-027 opcao (b)): a persistencia do PENDING acontece
     * em uma transacao curta (TransactionTemplate) e o order.created eh
     * publicado DEPOIS do commit — rollback nao publica fantasma. A saga
     * (runSaga) roda FORA da transacao DB; o contrato da API permanece (o
     * gateway espera o status final da saga na resposta do CreateOrder).
     */
    public OrderView create(long userId, List<ItemView> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("pedido sem itens");
        }
        Order order = transactionTemplate.execute(status -> {
            Order saved = orderRepository.save(new Order(userId));
            for (ItemView item : items) {
                orderItemRepository.save(new OrderItem(saved.getId(), item.productId(),
                        item.name(), item.quantity(), item.unitPrice()));
            }
            orderEventRepository.save(new OrderEvent(saved.getId(), "CREATED"));
            saved.setItems(orderItemRepository.findByOrderId(saved.getId()));
            return saved;
        });
        eventPublisher.publishCreated(order.getId(), order.getUserId(), total(order).doubleValue());
        return runSaga(order);
    }

    /**
     * Saga (ADR-006): ReserveStock por item + Charge. Sucesso -> CONFIRMED;
     * qualquer falha -> compensacao em ordem inversa (ReleaseStock + Refund
     * quando ja cobrado) -> CANCELLED. Sem transacao distribuida.
     *
     * Fase 5 / Task 02 (ADR-002): todas as chamadas tem deadline por chamada
     * e retry com backoff exponencial em UNAVAILABLE (GrpcRetry). Charge e
     * idempotente pela idempotency key (ADR-007), logo o retry é doubly-safe —
     * usa {@code GrpcRetry.callIdempotent}, que tambem retenta em
     * DEADLINE_EXCEEDED (D-028 opcao (c): endereca a flakiness de restarts do
     * payment). As demais (ReserveStock/ReleaseStock/Refund) nao sao
     * idempotentes e permanecem com retry so em UNAVAILABLE.
     */
    private OrderView runSaga(Order order) {
        List<ItemView> items = order.getItems().stream()
                .map(i -> new ItemView(i.getProductId(), i.getName(), i.getQuantity(), i.getUnitPrice()))
                .toList();
        List<ItemView> reserved = new ArrayList<>();
        boolean charged = false;
        try {
            for (ItemView item : items) {
                boolean ok = GrpcRetry.call("reserveStock(produto=" + item.productId() + ")",
                        () -> catalogStub
                                .withDeadlineAfter(CatalogClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                                .withCallCredentials(propagatedAuthorization())
                                .reserveStock(ReserveStockRequest.newBuilder()
                                        .setProductId(item.productId()).setQuantity(item.quantity()).build())
                                .getReserved());
                if (!ok) {
                    throw new IllegalStateException("estoque insuficiente para o produto " + item.productId());
                }
                reserved.add(item);
            }

            BigDecimal total = total(order);
            // Charge e idempotente pela key (order-<id>): retry tambem em
            // DEADLINE_EXCEEDED e doubly-safe (D-028 opcao (c)).
            var charge = GrpcRetry.callIdempotent("charge(pedido=" + order.getId() + ", key=order-" + order.getId() + ")",
                    () -> paymentStub
                            .withDeadlineAfter(PaymentClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                            .withCallCredentials(propagatedAuthorization())
                            .charge(ChargeRequest.newBuilder()
                                    .setOrderId(order.getId())
                                    .setAmount(total.doubleValue())
                                    .setIdempotencyKey("order-" + order.getId())
                                    .build()));
            String status = charge.getPayment().getStatus();
            charged = "APPROVED".equals(status);
            if (!charged) {
                throw new IllegalStateException("pagamento falhou (" + status + ")");
            }

            return transition(order, Order.Status.CONFIRMED, "CONFIRMED");
        } catch (Exception e) {
            log.warn("[saga] pedido {} falhou: {} -> compensando", order.getId(), e.getMessage());
            compensate(order, reserved, charged);
            return transition(order, Order.Status.CANCELLED, "CANCELLED");
        }
    }

    /** Compensacao: libera estoque reservado e estorna se ja cobrado. */
    private void compensate(Order order, List<ItemView> reserved, boolean charged) {
        for (ItemView item : reserved) {
            try {
                GrpcRetry.call("releaseStock(produto=" + item.productId() + ")",
                        () -> catalogStub.withDeadlineAfter(CatalogClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                                .withCallCredentials(propagatedAuthorization())
                                .releaseStock(ReleaseStockRequest.newBuilder()
                                        .setProductId(item.productId()).setQuantity(item.quantity()).build()));
            } catch (Exception e) {
                log.warn("[saga] release falhou para produto {}: {}", item.productId(), e.getMessage());
            }
        }
        if (charged) {
            try {
                GrpcRetry.call("refund(pedido=" + order.getId() + ")",
                        () -> paymentStub.withDeadlineAfter(PaymentClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                                .withCallCredentials(propagatedAuthorization())
                                .refund(com.estudo.payment.grpc.PaymentProto.RefundRequest.newBuilder()
                                        .setOrderId(order.getId()).build()));
            } catch (Exception e) {
                log.warn("[saga] refund falhou para pedido {}: {}", order.getId(), e.getMessage());
            }
        }
    }

    public OrderView get(long orderId) {
        return toView(find(orderId));
    }

    public List<OrderView> listByUser(long userId) {
        return orderRepository.findByUserId(userId).stream().map(this::toView).toList();
    }

    /** Todos os pedidos, sem filtro por usuario (area admin — Fase 9 / task 01). */
    public List<OrderView> listAll() {
        return orderRepository.findAll().stream().map(order -> {
            order.setItems(orderItemRepository.findByOrderId(order.getId()));
            return toView(order);
        }).toList();
    }

    /**
     * pending -> confirmed (uso direto/gRPC; a saga usa o mesmo caminho).
     * A transicao eh gerida por {@link #transition} (transacao curta +
     * publicacao pos-commit — D-027); nao precisa de @Transactional aqui.
     */
    public OrderView confirm(long orderId) {
        return transition(find(orderId), Order.Status.CONFIRMED, "CONFIRMED");
    }

    /** pending -> cancelled (uso direto/gRPC). */
    public OrderView cancel(long orderId) {
        return transition(find(orderId), Order.Status.CANCELLED, "CANCELLED");
    }

    /**
     * Transicao de estado em transacao curta (TransactionTemplate) +
     * publicacao do evento DEPOIS do commit (D-027 opcao (b) — Fase 11 /
     * task 03). Chamada pela saga (fora de transacao) e pelos endpoints
     * diretos confirm/cancel.
     */
    private OrderView transition(Order order, Order.Status next, String event) {
        double total = total(order).doubleValue();
        OrderView view = transactionTemplate.execute(status -> {
            requireStatus(order, Order.Status.PENDING, event.toLowerCase());
            order.setStatus(next);
            orderRepository.save(order);
            orderEventRepository.save(new OrderEvent(order.getId(), event));
            return toView(order);
        });
        if (next == Order.Status.CONFIRMED) {
            eventPublisher.publishConfirmed(order.getId(), order.getUserId(), total);
        } else {
            eventPublisher.publishCancelled(order.getId(), order.getUserId(), total);
        }
        return view;
    }

    private Order find(long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("pedido nao encontrado: " + orderId));
        order.setItems(orderItemRepository.findByOrderId(orderId));
        return order;
    }

    private void requireStatus(Order order, Order.Status expected, String action) {
        if (order.getStatus() != expected) {
            throw new IllegalStateException("pedido " + order.getId() + " esta em "
                    + order.getStatus() + " (nao pode ser " + action + ")");
        }
    }

    private BigDecimal total(Order order) {
        return order.getItems().stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private OrderView toView(Order order) {
        List<ItemView> items = order.getItems().stream()
                .map(i -> new ItemView(i.getProductId(), i.getName(), i.getQuantity(), i.getUnitPrice()))
                .toList();
        return new OrderView(order.getId(), order.getUserId(), order.getStatus().name(),
                order.getCreatedAt(), items, total(order));
    }
}