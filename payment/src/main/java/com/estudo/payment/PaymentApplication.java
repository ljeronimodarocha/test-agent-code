package com.estudo.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do payment-service (Fase 0). A cobranca com idempotency key,
 * o gateway externo simulado e o estorno chegam na Fase 3.
 */
@SpringBootApplication
public class PaymentApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentApplication.class, args);
    }
}