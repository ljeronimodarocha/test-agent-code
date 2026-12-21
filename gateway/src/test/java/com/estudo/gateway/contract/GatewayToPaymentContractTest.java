package com.estudo.gateway.contract;

import com.estudo.payment.grpc.PaymentProto.ListPaymentsRequest;
import com.estudo.payment.grpc.PaymentProto.ListPaymentsResponse;
import com.estudo.payment.grpc.PaymentProto.Payment;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import com.google.protobuf.Descriptors.FieldDescriptor;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static com.estudo.gateway.contract.ContractSupport.assertField;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Teste de contrato gateway -> payment (Fase 11 / task 11).
 *
 * Servidor gRPC fake em localhost + client stub do gateway + validacao do
 * descritor do payment.proto (copia do gateway). Cobre o RPC consumido pelo
 * PaymentAdapter: ListPayments (area admin, Fase 9 / task 01). Mudar o
 * payment.proto quebra estes testes.
 */
class GatewayToPaymentContractTest {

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
    void listPaymentsRespeitaContrato() {
        ListPaymentsResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listPayments(ListPaymentsRequest.newBuilder().build());

        assertEquals(1, response.getPaymentsList().size());
        Payment payment = response.getPaymentsList().get(0);
        assertEquals(1L, payment.getId());
        assertEquals(42, payment.getOrderId());
        assertEquals(79.90, payment.getAmount());
        assertEquals("APPROVED", payment.getStatus());
        assertEquals("order-42", payment.getIdempotencyKey());
    }

    @Test
    void protoPaymentTemContratoEstavel() {
        assertField(Payment.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(Payment.getDescriptor(), "order_id", 2, FieldDescriptor.Type.INT64);
        assertField(Payment.getDescriptor(), "amount", 3, FieldDescriptor.Type.DOUBLE);
        assertField(Payment.getDescriptor(), "status", 4, FieldDescriptor.Type.STRING);
        assertField(Payment.getDescriptor(), "idempotency_key", 5, FieldDescriptor.Type.STRING);

        assertField(ListPaymentsResponse.getDescriptor(), "payments", 1, FieldDescriptor.Type.MESSAGE);
    }

    /** Stub do payment-service que devolve um pagamento fixo (area admin). */
    static class FakePaymentServer extends PaymentServiceGrpc.PaymentServiceImplBase {
        @Override
        public void listPayments(ListPaymentsRequest request, StreamObserver<ListPaymentsResponse> observer) {
            observer.onNext(ListPaymentsResponse.newBuilder()
                    .addPayments(Payment.newBuilder().setId(1).setOrderId(42).setAmount(79.90)
                            .setStatus("APPROVED").setIdempotencyKey("order-42").build())
                    .build());
            observer.onCompleted();
        }
    }
}