package com.estudo.monolith.service;

import com.estudo.monolith.domain.Notification;
import com.estudo.monolith.repo.NotificationRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Notificacao simulada: persiste em notifications + log/console.
 * Na Fase 3 / Task 05 vira RabbitMQ + notification-service; a assinatura
 * ja nao depende do dominio Order (extraido na task 02).
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public void notifyOrderConfirmed(long orderId, long userId, BigDecimal total) {
        String message = "Pedido confirmado: id=" + orderId + " user=" + userId + " total=" + total;
        notificationRepository.save(new Notification(orderId, message));
        System.out.println("[notification] " + message);
    }
}