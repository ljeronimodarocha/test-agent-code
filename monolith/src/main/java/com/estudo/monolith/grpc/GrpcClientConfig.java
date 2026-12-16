package com.estudo.monolith.grpc;

import com.estudo.auth.grpc.AuthServiceGrpc;
import com.estudo.cart.grpc.CartServiceGrpc;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.notification.grpc.NotificationServiceGrpc;
import com.estudo.order.grpc.OrderServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do monolito para os servicos extraidos (ADR-002).
 * Fase 2/3: auth (9090), catalog (9091), cart (9092), order (9093) e
 * notification (9095, task 05). O payment (9094) eh chamado pelo
 * order-service (saga, task 04), nao pelo monolito. O deadline eh aplicado
 * POR CHAMADA nos services (descoberta das tasks anteriores).
 */
@Configuration
public class GrpcClientConfig {

    public static final long DEADLINE_SECONDS = 2;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel authChannel() {
        return ManagedChannelBuilder.forAddress("localhost", 9090).usePlaintext().build();
    }

    @Bean
    public AuthServiceGrpc.AuthServiceBlockingStub authStub(ManagedChannel authChannel) {
        return AuthServiceGrpc.newBlockingStub(authChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel catalogChannel() {
        return ManagedChannelBuilder.forAddress("localhost", 9091).usePlaintext().build();
    }

    @Bean
    public CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub(ManagedChannel catalogChannel) {
        return CatalogServiceGrpc.newBlockingStub(catalogChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel cartChannel() {
        return ManagedChannelBuilder.forAddress("localhost", 9092).usePlaintext().build();
    }

    @Bean
    public CartServiceGrpc.CartServiceBlockingStub cartStub(ManagedChannel cartChannel) {
        return CartServiceGrpc.newBlockingStub(cartChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel orderChannel() {
        return ManagedChannelBuilder.forAddress("localhost", 9093).usePlaintext().build();
    }

    @Bean
    public OrderServiceGrpc.OrderServiceBlockingStub orderStub(ManagedChannel orderChannel) {
        return OrderServiceGrpc.newBlockingStub(orderChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel notificationChannel() {
        return ManagedChannelBuilder.forAddress("localhost", 9095).usePlaintext().build();
    }

    @Bean
    public NotificationServiceGrpc.NotificationServiceBlockingStub notificationStub(
            ManagedChannel notificationChannel) {
        return NotificationServiceGrpc.newBlockingStub(notificationChannel);
    }
}