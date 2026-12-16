package com.estudo.notification.security;

import net.devh.boot.grpc.server.serverfactory.GrpcServerConfigurer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registra o interceptor de JWT no server gRPC (ADR-005 / Fase 4 Task 02).
 * Segredo compartilhado do estudo (mesmo do auth-service emissor e do gateway).
 */
@Configuration
public class GrpcSecurityConfig {

    @Bean
    public GrpcServerConfigurer jwtAuthInterceptor(@Value("${jwt.secret}") String secret) {
        JwtAuthInterceptor interceptor = new JwtAuthInterceptor(secret);
        return builder -> builder.intercept(interceptor);
    }
}