package com.estudo.order.grpc;

import com.estudo.payment.grpc.PaymentServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do order-service para o payment-service (saga: Charge/Refund
 * com idempotency key). Deadline maior que o do catalog para cobrir o
 * atraso aleatorio do gateway simulado.
 */
@Configuration
public class PaymentClientConfig {

    public static final String PAYMENT_SERVICE_ADDRESS = "localhost";
    public static final int PAYMENT_SERVICE_PORT = 9094;
    public static final long DEADLINE_SECONDS = 3;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel paymentChannel() {
        return ManagedChannelBuilder.forAddress(PAYMENT_SERVICE_ADDRESS, PAYMENT_SERVICE_PORT)
                .usePlaintext()
                .build();
    }

    @Bean
    public PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub(ManagedChannel paymentChannel) {
        return PaymentServiceGrpc.newBlockingStub(paymentChannel);
    }
}