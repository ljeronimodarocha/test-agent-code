package com.estudo.cart.grpc;

import com.estudo.catalog.grpc.CatalogServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do cart-service para o catalog-service (snapshot de produto no
 * AddItem). Deadline aplicado por chamada no CartService.
 */
@Configuration
public class CatalogClientConfig {

    public static final String CATALOG_SERVICE_ADDRESS = "localhost";
    public static final int CATALOG_SERVICE_PORT = 9091;
    public static final long DEADLINE_SECONDS = 2;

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