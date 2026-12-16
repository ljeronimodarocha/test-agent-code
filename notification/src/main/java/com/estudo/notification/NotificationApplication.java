package com.estudo.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do notification-service (Fase 0). O consumo de eventos
 * (order.confirmed/cancelled) e a simulacao de envio chegam na Fase 3.
 */
@SpringBootApplication
public class NotificationApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}