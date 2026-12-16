package com.estudo.order.grpc;

import com.estudo.order.observability.GrpcTracing;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do order-service para o payment-service (saga: Charge/Refund
 * com idempotency key). Deadline maior que o do catalog para cobrir o
 * atraso aleatorio do gateway simulado.
 *
 * Host configuravel (Fase 6 / Kubernetes): default "localhost"; em K8s
 * GRPC_SERVICE_PAYMENT_HOST=payment (Service do cluster). Porta fixa 9094.
 */
@Configuration
public class PaymentClientConfig {

    public static final int PAYMENT_SERVICE_PORT = 9094;
    public static final long DEADLINE_SECONDS = 3;

    @Value("${grpc.service.payment.host:localhost}")
    private String paymentHost;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel paymentChannel() {
        return ManagedChannelBuilder.forAddress(paymentHost, PAYMENT_SERVICE_PORT)
                .usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub(ManagedChannel paymentChannel) {
        return PaymentServiceGrpc.newBlockingStub(paymentChannel);
    }
}