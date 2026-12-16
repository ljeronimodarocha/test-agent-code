package com.estudo.monolith.service;

import com.estudo.monolith.domain.Notification;
import com.estudo.monolith.domain.Order;
import com.estudo.monolith.repo.NotificationRepository;
import org.springframework.stereotype.Service;

/** Notificacao simulada: persiste em notifications + log/console (na Fase 3 vira RabbitMQ + notification service). */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public void notifyOrderConfirmed(Order order) {
        String message = "Pedido confirmado: id=" + order.getId()
                + " user=" + order.getUserId()
                + " total=" + order.getTotal();
        notificationRepository.save(new Notification(order.getId(), message));
        System.out.println("[notification] " + message);
    }
}