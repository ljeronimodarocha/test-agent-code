package com.estudo.cart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do cart-service (Fase 0). O carrinho por usuario e o checkout
 * (chamada gRPC ao order-service) chegam na Fase 3.
 */
@SpringBootApplication
public class CartApplication {
    public static void main(String[] args) {
        SpringApplication.run(CartApplication.class, args);
    }
}