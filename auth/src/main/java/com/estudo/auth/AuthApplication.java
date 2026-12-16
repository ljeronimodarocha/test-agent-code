package com.estudo.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do auth-service (Fase 0). A API gRPC (Register/Login/Refresh/GetMe)
 * e o banco proprio chegam nas fases seguintes.
 */
@SpringBootApplication
public class AuthApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}