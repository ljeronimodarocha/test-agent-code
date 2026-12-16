package com.estudo.auth.security;

import net.devh.boot.grpc.server.serverfactory.GrpcServerConfigurer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registra o interceptor de JWT no server gRPC (ADR-005 / Fase 4 Task 02).
 * Reusa o segredo ja usado pelo emissor (auth.jwt.secret).
 */
@Configuration
public class GrpcSecurityConfig {

    @Bean
    public GrpcServerConfigurer jwtAuthInterceptor(@Value("${auth.jwt.secret}") String secret) {
        JwtAuthInterceptor interceptor = new JwtAuthInterceptor(secret);
        return builder -> builder.intercept(interceptor);
    }
}