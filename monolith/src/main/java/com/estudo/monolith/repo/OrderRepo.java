package com.estudo.monolith.repo;

import com.estudo.monolith.domain.Order;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Repositorio em memoria de pedidos. */
@Repository
public class OrderRepo {

    private final Map<Long, Order> orders = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    public Order save(long userId) {
        Order order = new Order(sequence.getAndIncrement(), userId);
        orders.put(order.getId(), order);
        return order;
    }

    public Optional<Order> findById(long id) {
        return Optional.ofNullable(orders.get(id));
    }

    public List<Order> findByUser(long userId) {
        return orders.values().stream().filter(o -> o.getUserId() == userId).toList();
    }
}