package com.estudo.monolith.web;

import com.estudo.monolith.service.OrderService;
import com.estudo.monolith.service.OrderService.OrderView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Pedidos: checkout + listagem/consulta delegados ao order-service via gRPC
 * (Fase 3 / Task 02). userId vem do token via AuthFilter.
 */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/checkout")
    public OrderView checkout(HttpServletRequest request) {
        return orderService.checkout(userId(request));
    }

    @GetMapping
    public List<OrderView> list(HttpServletRequest request) {
        return orderService.listByUser(userId(request));
    }

    @GetMapping("/{id}")
    public OrderView get(@PathVariable long id) {
        return orderService.get(id);
    }

    private long userId(HttpServletRequest request) {
        return (long) request.getAttribute("userId");
    }
}