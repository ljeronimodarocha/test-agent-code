package com.estudo.monolith.service;

import com.estudo.monolith.domain.Cart;
import com.estudo.monolith.domain.Order;
import com.estudo.monolith.domain.OrderEvent;
import com.estudo.monolith.domain.OrderItem;
import com.estudo.monolith.repo.CartItemRepository;
import com.estudo.monolith.repo.OrderEventRepository;
import com.estudo.monolith.repo.OrderItemRepository;
import com.estudo.monolith.repo.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Pedido + checkout: cria pedido do carrinho, cobra (payment simulado), registra eventos, notifica.
 *  Persistencia: orders + order_items + order_events + payments + notifications. */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEventRepository orderEventRepository;
    private final CartItemRepository cartItemRepository;
    private final CartService cartService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderEventRepository orderEventRepository, CartItemRepository cartItemRepository,
                        CartService cartService, PaymentService paymentService,
                        NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderEventRepository = orderEventRepository;
        this.cartItemRepository = cartItemRepository;
        this.cartService = cartService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
    }

    @Transactional
    public Order checkout(long userId) {
        Cart cart = cartService.get(userId);
        if (cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("carrinho vazio: nada para fazer checkout");
        }

        Order order = orderRepository.save(new Order(userId));
        for (var item : cart.getItems()) {
            orderItemRepository.save(new OrderItem(order.getId(), item.getProductId(),
                    item.getName(), item.getQuantity(), item.getUnitPrice()));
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

        cartItemRepository.deleteByCartId(cart.getId());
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