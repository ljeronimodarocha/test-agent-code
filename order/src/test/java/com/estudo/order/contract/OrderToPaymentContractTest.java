package com.estudo.order.contract;

import com.estudo.order.contract.OrderToCatalogContractTest;
import com.estudo.payment.grpc.PaymentProto.ChargeRequest;
import com.estudo.payment.grpc.PaymentProto.ChargeResponse;
import com.estudo.payment.grpc.PaymentProto.Payment;
import com.estudo.payment.grpc.PaymentProto.RefundRequest;
import com.estudo.payment.grpc.PaymentProto.RefundResponse;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import com.google.protobuf.Descriptors.Descriptor;
import com.google.protobuf.Descriptors.FieldDescriptor;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste de contrato order -> payment (Fase 5 / Task 04, D-004 opcao (b)).
 *
 * Integracao real (servidor gRPC em localhost + client stub do order) +
 * validacao do descritor do .proto. Cobre Charge (com idempotency_key,
 * ADR-007/D-003) e Refund (cancelamento da saga). Mudar o payment.proto
 * quebra estes testes.
 */
class OrderToPaymentContractTest {

    private Server server;
    private ManagedChannel channel;
    private PaymentServiceGrpc.PaymentServiceBlockingStub stub;
    private FakePaymentServer fake;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakePaymentServer();
        server = ServerBuilder.forPort(0).addService(fake).build();
        server.start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort())
                .usePlaintext().build();
        stub = PaymentServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        if (channel != null) {
            channel.shutdown();
        }
        if (server != null) {
            server.shutdown();
        }
    }

    @Test
    void chargeRespeitaContrato() {
        ChargeResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .charge(ChargeRequest.newBuilder()
                        .setOrderId(42).setAmount(79.90).setIdempotencyKey("order-42").build());
        assertNotNull(response.getPayment());
        assertEquals(42, response.getPayment().getOrderId());
        assertEquals(79.90, response.getPayment().getAmount());
        assertEquals("APPROVED", response.getPayment().getStatus());
        assertEquals("order-42", response.getPayment().getIdempotencyKey());
        // primeira cobranca com esta key: nao deduplicada
        assertEquals(false, response.getDeduplicated());
        // o servidor recebeu exatamente o payload serializado pelo cliente
        assertNotNull(fake.lastCharge);
        assertEquals(42, fake.lastCharge.getOrderId());
        assertEquals(79.90, fake.lastCharge.getAmount());
        assertEquals("order-42", fake.lastCharge.getIdempotencyKey());
    }

    @Test
    void deduplicacaoRealMesmaKeyRetornaMesmaResposta() {
        // (Fase 11 / task 11, passo 4) o fake passa a ser stateful por
        // idempotency_key: a segunda cobranca com a MESMA key devolve a MESMA
        // resposta (deduplicated=true, mesmo id/amount/status) — cobre o
        // comportamento de deduplicacao real (D-003), nao so o descritor.
        ChargeRequest request = ChargeRequest.newBuilder()
                .setOrderId(42).setAmount(79.90).setIdempotencyKey("order-42").build();

        ChargeResponse first = stub.withDeadlineAfter(5, TimeUnit.SECONDS).charge(request);
        ChargeResponse second = stub.withDeadlineAfter(5, TimeUnit.SECONDS).charge(request);

        assertEquals(false, first.getDeduplicated());
        assertEquals(true, second.getDeduplicated());
        assertEquals(first.getPayment().getId(), second.getPayment().getId());
        assertEquals(first.getPayment().getAmount(), second.getPayment().getAmount());
        assertEquals(first.getPayment().getStatus(), second.getPayment().getStatus());
        assertEquals(first.getPayment().getIdempotencyKey(), second.getPayment().getIdempotencyKey());
    }

    @Test
    void keysDistintasCobramEntidadesDistintas() {
        // (Fase 11 / task 11, passo 4) keys distintas -> pagamentos distintos
        // (nao deduplicados): idempotency_key e a chave de deduplicacao.
        ChargeResponse a = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .charge(ChargeRequest.newBuilder()
                        .setOrderId(42).setAmount(79.90).setIdempotencyKey("order-42").build());
        ChargeResponse b = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .charge(ChargeRequest.newBuilder()
                        .setOrderId(43).setAmount(50.00).setIdempotencyKey("order-43").build());

        assertEquals(false, a.getDeduplicated());
        assertEquals(false, b.getDeduplicated());
        assertEquals(42, a.getPayment().getOrderId());
        assertEquals(43, b.getPayment().getOrderId());
        assertEquals("order-42", a.getPayment().getIdempotencyKey());
        assertEquals("order-43", b.getPayment().getIdempotencyKey());
    }

    @Test
    void refundRespeitaContrato() {
        RefundResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .refund(RefundRequest.newBuilder().setOrderId(42).build());
        assertNotNull(response.getPayment());
        assertEquals(42, response.getPayment().getOrderId());
        assertEquals("REFUNDED", response.getPayment().getStatus());
        assertNotNull(fake.lastRefund);
        assertEquals(42, fake.lastRefund.getOrderId());
    }

    @Test
    void protoChargeRefundTemContratoEstavel() {
        Descriptor chargeReq = ChargeRequest.getDescriptor();
        OrderToCatalogContractTest.assertField(chargeReq, "order_id", 1, FieldDescriptor.Type.INT64);
        OrderToCatalogContractTest.assertField(chargeReq, "amount", 2, FieldDescriptor.Type.DOUBLE);
        OrderToCatalogContractTest.assertField(chargeReq, "idempotency_key", 3, FieldDescriptor.Type.STRING);

        Descriptor chargeRes = ChargeResponse.getDescriptor();
        OrderToCatalogContractTest.assertField(chargeRes, "payment", 1, FieldDescriptor.Type.MESSAGE);
        OrderToCatalogContractTest.assertField(chargeRes, "deduplicated", 2, FieldDescriptor.Type.BOOL);

        Descriptor payment = Payment.getDescriptor();
        OrderToCatalogContractTest.assertField(payment, "id", 1, FieldDescriptor.Type.INT64);
        OrderToCatalogContractTest.assertField(payment, "order_id", 2, FieldDescriptor.Type.INT64);
        OrderToCatalogContractTest.assertField(payment, "amount", 3, FieldDescriptor.Type.DOUBLE);
        OrderToCatalogContractTest.assertField(payment, "status", 4, FieldDescriptor.Type.STRING);
        OrderToCatalogContractTest.assertField(payment, "idempotency_key", 5, FieldDescriptor.Type.STRING);

        Descriptor refundReq = RefundRequest.getDescriptor();
        OrderToCatalogContractTest.assertField(refundReq, "order_id", 1, FieldDescriptor.Type.INT64);

        Descriptor refundRes = RefundResponse.getDescriptor();
        OrderToCatalogContractTest.assertField(refundRes, "payment", 1, FieldDescriptor.Type.MESSAGE);
    }

    /**
     * Stub do payment-service STATEFUL por idempotency_key (Fase 11 / task 11):
     * a primeira cobranca com uma key cria o pagamento (deduplicated=false);
     * a segunda com a MESMA key devolve o MESMO pagamento (deduplicated=true),
     * simulando a unicidade no banco (D-003).
     */
    static class FakePaymentServer extends PaymentServiceGrpc.PaymentServiceImplBase {
        ChargeRequest lastCharge;
        RefundRequest lastRefund;
        private final Map<String, Payment> byKey = new HashMap<>();

        @Override
        public void charge(ChargeRequest request, StreamObserver<ChargeResponse> observer) {
            lastCharge = request;
            Payment existing = byKey.get(request.getIdempotencyKey());
            if (existing != null) {
                observer.onNext(ChargeResponse.newBuilder()
                        .setPayment(existing).setDeduplicated(true).build());
                observer.onCompleted();
                return;
            }
            Payment payment = Payment.newBuilder()
                    .setId(1).setOrderId(request.getOrderId()).setAmount(request.getAmount())
                    .setStatus("APPROVED").setIdempotencyKey(request.getIdempotencyKey())
                    .build();
            byKey.put(request.getIdempotencyKey(), payment);
            observer.onNext(ChargeResponse.newBuilder()
                    .setPayment(payment).setDeduplicated(false).build());
            observer.onCompleted();
        }

        @Override
        public void refund(RefundRequest request, StreamObserver<RefundResponse> observer) {
            lastRefund = request;
            observer.onNext(RefundResponse.newBuilder()
                    .setPayment(Payment.newBuilder()
                            .setId(1).setOrderId(request.getOrderId()).setAmount(79.90)
                            .setStatus("REFUNDED").setIdempotencyKey("order-" + request.getOrderId())
                            .build())
                    .build());
            observer.onCompleted();
        }
    }
}