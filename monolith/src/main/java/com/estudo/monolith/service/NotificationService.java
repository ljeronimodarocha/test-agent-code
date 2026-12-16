package com.estudo.monolith.service;

import com.estudo.monolith.domain.Order;
import org.springframework.stereotype.Service;

/** Notificacao simulada: log/console ao confirmar pedido (na Fase 3 vira RabbitMQ + notification service). */
@Service
public class NotificationService {

    public void notifyOrderConfirmed(Order order) {
        System.out.println("[notification] pedido confirmado: id=" + order.getId()
                + " user=" + order.getUserId()
                + " total=" + order.getTotal()
                + " items=" + order.getItems().size());
    }
}