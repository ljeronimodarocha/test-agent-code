package com.estudo.rabbitlab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Lab RabbitMQ (Fase 0 / Task 05, ADR-003): exchange topic, consumidor,
 * retry com backoff e DLQ. Na Fase 3 os eventos reais (order.*) usam este padrao.
 */
@SpringBootApplication
public class RabbitMqLabApplication {
    public static void main(String[] args) {
        SpringApplication.run(RabbitMqLabApplication.class, args);
    }
}