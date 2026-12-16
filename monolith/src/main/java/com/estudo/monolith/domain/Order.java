package com.estudo.monolith.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Pedido do fluxo de checkout. */
public class Order {

    public enum Status { CREATED, PAID, CONFIRMED, CANCELLED }

    private final long id;
    private final long userId;
    private final List<OrderItem> items = new ArrayList<>();
    private Status status = Status.CREATED;

    public Order(long id, long userId) {
        this.id = id;
        this.userId = userId;
    }

    public long getId() {
        return id;
    }

    public long getUserId() {
        return userId;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public BigDecimal getTotal() {
        return items.stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}