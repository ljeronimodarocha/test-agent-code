package com.estudo.monolith.service;

import com.estudo.monolith.domain.Order;
import com.estudo.monolith.domain.OrderEvent;
import com.estudo.monolith.domain.OrderItem;
import com.estudo.monolith.repo.OrderEventRepository;
import com.estudo.monolith.repo.OrderItemRepository;
import com.estudo.monolith.repo.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Pedido + checkout do monolito (Fase 3 / Task 01): o carrinho vem do
 * cart-service via gRPC (CartService delega); o pedido ainda e criado localmente
 * (order-service sai na task 02). Persistencia: orders + order_items +
 * order_events + payments + notifications.
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEventRepository orderEventRepository;
    private final CartService cartService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderEventRepository orderEventRepository, CartService cartService,
                        PaymentService paymentService, NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderEventRepository = orderEventRepository;
        this.cartService = cartService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
    }

    @Transactional
    public Order checkout(long userId) {
        var cart = cartService.get(userId);
        if (cart.items().isEmpty()) {
            throw new IllegalArgumentException("carrinho vazio: nada para fazer checkout");
        }

        Order order = orderRepository.save(new Order(userId));
        for (var item : cart.items()) {
            orderItemRepository.save(new OrderItem(order.getId(), item.productId(),
                    item.name(), item.quantity(), item.unitPrice()));
        }
        order.setItems(orderItemRepository.findByOrderId(order.getId()));

        paymentService.charge(order.getId(), order.getTotal());
        order.setStatus(Order.Status.PAID);
        orderRepository.save(order);
        orderEventRepository.save(new OrderEvent(order.getId(), "PAID"));

        notificationService.notifyOrderConfirmed(order);
        order.setStatus(Order.Status.CONFIRMED);
        orderRepository.save(order);
        orderEventRepository.save(new OrderEvent(order.getId(), "CONFIRMED"));

        cartService.clear(userId); // limpa o carrinho no cart-service via gRPC
        return order;
    }

    public Order get(long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("pedido nao encontrado: " + orderId));
        order.setItems(orderItemRepository.findByOrderId(orderId));
        return order;
    }

    public List<Order> listByUser(long userId) {
        List<Order> orders = orderRepository.findByUserId(userId);
        orders.forEach(o -> o.setItems(orderItemRepository.findByOrderId(o.getId())));
        return orders;
    }
}