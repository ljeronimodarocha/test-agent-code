package com.estudo.order.service;

import com.estudo.order.domain.Order;
import com.estudo.order.domain.OrderEvent;
import com.estudo.order.domain.OrderItem;
import com.estudo.order.events.OrderEventPublisher;
import com.estudo.order.repo.OrderEventRepository;
import com.estudo.order.repo.OrderItemRepository;
import com.estudo.order.repo.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Regras do order-service (orquestrador da saga, ADR-006):
 * maquina de estados PENDING -> CONFIRMED/CANCELLED + eventos RabbitMQ.
 */
@Service
public class OrderService {

    public record ItemView(long productId, String name, int quantity, BigDecimal unitPrice) {
    }

    public record OrderView(long id, long userId, String status, Instant createdAt,
                            List<ItemView> items, BigDecimal total) {
    }

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEventRepository orderEventRepository;
    private final OrderEventPublisher eventPublisher;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderEventRepository orderEventRepository, OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderEventRepository = orderEventRepository;
        this.eventPublisher = eventPublisher;
    }

    /** Cria pedido PENDING a partir do snapshot do carrinho + publica order.created. */
    @Transactional
    public OrderView create(long userId, List<ItemView> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("pedido sem itens");
        }
        Order order = orderRepository.save(new Order(userId));
        for (ItemView item : items) {
            orderItemRepository.save(new OrderItem(order.getId(), item.productId(),
                    item.name(), item.quantity(), item.unitPrice()));
        }
        order.setItems(orderItemRepository.findByOrderId(order.getId()));
        orderEventRepository.save(new OrderEvent(order.getId(), "CREATED"));
        eventPublisher.publishCreated(order.getId(), order.getUserId(), total(order).doubleValue());
        return toView(order);
    }

    public OrderView get(long orderId) {
        return toView(find(orderId));
    }

    public List<OrderView> listByUser(long userId) {
        return orderRepository.findByUserId(userId).stream().map(this::toView).toList();
    }

    /** pending -> confirmed (pagamento aprovado; usado pela saga/task 04 e pelo monolito ate la). */
    @Transactional
    public OrderView confirm(long orderId) {
        Order order = find(orderId);
        requireStatus(order, Order.Status.PENDING, "confirmar");
        order.setStatus(Order.Status.CONFIRMED);
        orderRepository.save(order);
        orderEventRepository.save(new OrderEvent(order.getId(), "CONFIRMED"));
        eventPublisher.publishConfirmed(order.getId(), order.getUserId(), total(order).doubleValue());
        return toView(order);
    }

    /** pending -> cancelled (compensacao; usado pela saga/task 04). */
    @Transactional
    public OrderView cancel(long orderId) {
        Order order = find(orderId);
        requireStatus(order, Order.Status.PENDING, "cancelar");
        order.setStatus(Order.Status.CANCELLED);
        orderRepository.save(order);
        orderEventRepository.save(new OrderEvent(order.getId(), "CANCELLED"));
        eventPublisher.publishCancelled(order.getId(), order.getUserId(), total(order).doubleValue());
        return toView(order);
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