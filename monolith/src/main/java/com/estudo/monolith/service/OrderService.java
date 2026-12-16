package com.estudo.monolith.service;

import com.estudo.monolith.domain.Cart;
import com.estudo.monolith.domain.Order;
import com.estudo.monolith.domain.OrderItem;
import com.estudo.monolith.repo.OrderRepo;
import org.springframework.stereotype.Service;

/** Pedido + checkout: cria pedido do carrinho, cobra (payment simulado), confirma e notifica. */
@Service
public class OrderService {

    private final OrderRepo orderRepo;
    private final CartService cartService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;

    public OrderService(OrderRepo orderRepo, CartService cartService,
                        PaymentService paymentService, NotificationService notificationService) {
        this.orderRepo = orderRepo;
        this.cartService = cartService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
    }

    public Order checkout(long userId) {
        Cart cart = cartService.get(userId);
        if (cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("carrinho vazio: nada para fazer checkout");
        }

        Order order = orderRepo.save(userId);
        for (var item : cart.getItems()) {
            order.getItems().add(new OrderItem(item.productId(), item.name(), item.quantity(), item.unitPrice()));
        }

        var payment = paymentService.charge(order.getId(), order.getTotal());
        order.setStatus(Order.Status.PAID);

        notificationService.notifyOrderConfirmed(order);
        order.setStatus(Order.Status.CONFIRMED);

        cartService.clear(userId);
        return order;
    }

    public Order get(long orderId) {
        return orderRepo.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("pedido nao encontrado: " + orderId));
    }

    public java.util.List<Order> listByUser(long userId) {
        return orderRepo.findByUser(userId);
    }
}