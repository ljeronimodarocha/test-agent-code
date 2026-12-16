package com.estudo.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do API Gateway (Fase 0). A traducao REST externo -> gRPC interno
 * e a validacao/propagacao de JWT chegam na Fase 4.
 */
@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}