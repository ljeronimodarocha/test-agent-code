package com.estudo.gateway.adapter;

import com.estudo.gateway.config.GrpcClientConfig;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.support.RestSupport;
import com.estudo.payment.grpc.PaymentProto.ListPaymentsRequest;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Tradus REST->gRPC do payment-service (Fase 9 / task 01): o gateway passa a
 * falar com o payment diretamente (antes so o order-service chamava payment,
 * internamente na saga). GET /admin/payments vira ListPayments e devolve os
 * pagamentos (id, orderId, amount, status, idempotencyKey).
 */
@Component
public class PaymentAdapter extends AbstractRestAdapter {

    private final PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub;

    public PaymentAdapter(RestSupport support, TokenService tokenService,
                          PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub) {
        super(support, tokenService);
        this.paymentStub = paymentStub;
    }

    @Override
    public Map<String, Function<ServerWebExchange, Mono<Void>>> handlers() {
        return Map.of(
                "admin-payments", this::listAll);
    }

    private Mono<Void> listAll(ServerWebExchange exchange) {
        return grpcCall(() -> propagate(paymentStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .listPayments(ListPaymentsRequest.newBuilder().build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        response.getPaymentsList().stream().map(this::toView).toList()));
    }

    private Map<String, Object> toView(com.estudo.payment.grpc.PaymentProto.Payment payment) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", payment.getId());
        view.put("orderId", payment.getOrderId());
        view.put("amount", BigDecimal.valueOf(payment.getAmount()));
        view.put("status", payment.getStatus());
        view.put("idempotencyKey", payment.getIdempotencyKey());
        return view;
    }
}