package com.estudo.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API Gateway (Fase 4): a unica borda REST do sistema. Traduz as chamadas
 * REST externas em gRPC interno (ADR-002) e, na task 02, valida o JWT e
 * propaga o token nos metadados gRPC (ADR-005).
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}