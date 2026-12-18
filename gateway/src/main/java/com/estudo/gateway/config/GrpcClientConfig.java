package com.estudo.gateway.config;

import com.estudo.auth.grpc.AuthServiceGrpc;
import com.estudo.cart.grpc.CartServiceGrpc;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.notification.grpc.NotificationServiceGrpc;
import com.estudo.gateway.observability.GrpcTracing;
import com.estudo.order.grpc.OrderServiceGrpc;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do gateway (ADR-002): auth (9090), catalog (9091), cart
 * (9092), order (9093), payment (9094) e notification (9095). Ate a Fase 9
 * o payment (9094) era chamado apenas internamente pelo order-service
 * (saga, ADR-006); a area admin lista pagamentos diretamente (task 01).
 * O deadline eh aplicado POR CHAMADA nos adapters (mesma descoberta das
 * fases anteriores).
 *
 * Hosts configuraveis (Fase 6 / Kubernetes): default "localhost" (rodada
 * local); em Kubernetes cada host aponta para o Service do cluster
 * (ex.: GRPC_SERVICE_CATALOG_HOST=catalog). As portas sao fixas (9090-9095).
 */
@Configuration
public class GrpcClientConfig {

    public static final long DEADLINE_SECONDS = 2;

    @Value("${grpc.service.auth.host:localhost}")
    private String authHost;

    @Value("${grpc.service.catalog.host:localhost}")
    private String catalogHost;

    @Value("${grpc.service.cart.host:localhost}")
    private String cartHost;

    @Value("${grpc.service.order.host:localhost}")
    private String orderHost;

    @Value("${grpc.service.payment.host:localhost}")
    private String paymentHost;

    @Value("${grpc.service.notification.host:localhost}")
    private String notificationHost;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel authChannel() {
        return ManagedChannelBuilder.forAddress(authHost, 9090).usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public AuthServiceGrpc.AuthServiceBlockingStub authStub(ManagedChannel authChannel) {
        return AuthServiceGrpc.newBlockingStub(authChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel catalogChannel() {
        return ManagedChannelBuilder.forAddress(catalogHost, 9091).usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub(ManagedChannel catalogChannel) {
        return CatalogServiceGrpc.newBlockingStub(catalogChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel cartChannel() {
        return ManagedChannelBuilder.forAddress(cartHost, 9092).usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public CartServiceGrpc.CartServiceBlockingStub cartStub(ManagedChannel cartChannel) {
        return CartServiceGrpc.newBlockingStub(cartChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel orderChannel() {
        return ManagedChannelBuilder.forAddress(orderHost, 9093).usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public OrderServiceGrpc.OrderServiceBlockingStub orderStub(ManagedChannel orderChannel) {
        return OrderServiceGrpc.newBlockingStub(orderChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel paymentChannel() {
        return ManagedChannelBuilder.forAddress(paymentHost, 9094).usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub(ManagedChannel paymentChannel) {
        return PaymentServiceGrpc.newBlockingStub(paymentChannel);
    }

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel notificationChannel() {
        return ManagedChannelBuilder.forAddress(notificationHost, 9095).usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public NotificationServiceGrpc.NotificationServiceBlockingStub notificationStub(
            ManagedChannel notificationChannel) {
        return NotificationServiceGrpc.newBlockingStub(notificationChannel);
    }
}