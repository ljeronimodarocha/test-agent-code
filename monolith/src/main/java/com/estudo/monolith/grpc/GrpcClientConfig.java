package com.estudo.monolith.grpc;

import com.estudo.auth.grpc.AuthServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Cliente gRPC do monolito para os serviços extraidos (ADR-002).
 * Fase 2 / Task 01: auth-service em localhost:9090, com deadline obrigatorio.
 */
@Configuration
public class GrpcClientConfig {

    public static final String AUTH_SERVICE_ADDRESS = "localhost";
    public static final int AUTH_SERVICE_PORT = 9090;
    public static final long DEADLINE_SECONDS = 2;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel authChannel() {
        return ManagedChannelBuilder.forAddress(AUTH_SERVICE_ADDRESS, AUTH_SERVICE_PORT)
                .usePlaintext()
                .build();
    }

    @Bean
    public AuthServiceGrpc.AuthServiceBlockingStub authStub(ManagedChannel authChannel) {
        // O deadline eh aplicado POR CHAMADA no AuthService (withDeadlineAfter e
        // timestamp absoluto: aplica-lo aqui estouraria antes de qualquer chamada).
        return AuthServiceGrpc.newBlockingStub(authChannel);
    }
}