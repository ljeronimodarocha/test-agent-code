package com.estudo.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * notification-service (Fase 3 / Task 05): consome eventos de pedido do
 * RabbitMQ (exchange "orders.events": order.created/confirmed/cancelled),
 * simula o envio (log/console) e persiste o historico em notifications
 * (ADR-009 + D-005 opcao (b)). expoe ListNotifications via gRPC (9095).
 */
@SpringBootApplication
public class NotificationApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}