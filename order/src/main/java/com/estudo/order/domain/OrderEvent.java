package com.estudo.order.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Evento da maquina de estados (auditavel). Tabela: order_events. */
@Entity
@Table(name = "order_events")
public class OrderEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private String event;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public OrderEvent() {
    }

    public OrderEvent(Long orderId, String event) {
        this.orderId = orderId;
        this.event = event;
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getEvent() {
        return event;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}