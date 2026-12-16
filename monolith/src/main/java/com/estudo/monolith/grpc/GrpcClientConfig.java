package com.estudo.monolith.grpc;

import com.estudo.auth.grpc.AuthServiceGrpc;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do monolito para os servicos extraidos (ADR-002).
 * Fase 2: auth-service (9090) e catalog-service (9091). O deadline eh
 * aplicado POR CHAMADA nos services (descoberta da Task 01).
 */
@Configuration
public class GrpcClientConfig {

    public static final String AUTH_SERVICE_ADDRESS = "localhost";
    public static final int AUTH_SERVICE_PORT = 9090;
    public static final String CATALOG_SERVICE_ADDRESS = "localhost";
    public static final int CATALOG_SERVICE_PORT = 9091;
    public static final long DEADLINE_SECONDS = 2;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel authChannel() {
        return ManagedChannelBuilder.forAddress(AUTH_SERVICE_ADDRESS, AUTH_SERVICE_PORT)
                .usePlaintext()
                .build();
    }

    @Bean
    public AuthServiceGrpc.AuthServiceBlockingStub authStub(ManagedChannel authChannel) {
        return AuthServiceGrpc.newBlockingStub(authChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel catalogChannel() {
        return ManagedChannelBuilder.forAddress(CATALOG_SERVICE_ADDRESS, CATALOG_SERVICE_PORT)
                .usePlaintext()
                .build();
    }

    @Bean
    public CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub(ManagedChannel catalogChannel) {
        return CatalogServiceGrpc.newBlockingStub(catalogChannel);
    }
}