package com.estudo.monolith.service;

import com.estudo.monolith.grpc.GrpcClientConfig;
import com.estudo.payment.grpc.PaymentProto.ChargeRequest;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import io.grpc.StatusRuntimeException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

/**
 * Pagamento do monolito apos a extracao (Fase 3 / Task 03): a cobranca
 * delega ao payment-service via gRPC. A idempotency key eh derivada do
 * pedido ("order-&lt;id&gt;") — retry do mesmo pedido nao duplica cobranca
 * (ADR-007 / D-003 opcao (a)).
 */
@Service
public class PaymentService {

    public record ChargeView(long paymentId, long orderId, BigDecimal amount, String status,
                             boolean deduplicated) {
    }

    private final PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub;

    public PaymentService(PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub) {
        this.paymentStub = paymentStub;
    }

    public ChargeView charge(long orderId, BigDecimal amount) {
        try {
            var response = paymentStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS + 1, TimeUnit.SECONDS)
                    .charge(ChargeRequest.newBuilder()
                            .setOrderId(orderId)
                            .setAmount(amount.doubleValue())
                            .setIdempotencyKey("order-" + orderId)
                            .build());
            var payment = response.getPayment();
            return new ChargeView(payment.getId(), payment.getOrderId(),
                    BigDecimal.valueOf(payment.getAmount()), payment.getStatus(),
                    response.getDeduplicated());
        } catch (StatusRuntimeException e) {
            throw new IllegalStateException(
                    "payment-service falhou: " + e.getStatus().getCode() + " " + e.getStatus().getDescription());
        }
    }
}