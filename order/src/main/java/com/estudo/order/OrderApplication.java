package com.estudo.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do order-service (Fase 0). A maquina de estados do pedido e a
 * orquestracao da saga (ReserveStock -> Charge) chegam na Fase 3.
 */
@SpringBootApplication
public class OrderApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}