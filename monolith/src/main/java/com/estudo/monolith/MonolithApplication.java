package com.estudo.monolith;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Monolito de referencia (Fase 1): auth, catalog, cart, order, payment e
 * notification em um unico processo, com persistencia em memoria.
 * Na task 02 o schema real (Flyway + JPA + Postgres) sera introduzido.
 */
@SpringBootApplication
public class MonolithApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonolithApplication.class, args);
    }
}