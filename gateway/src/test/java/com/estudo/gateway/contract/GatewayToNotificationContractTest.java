package com.estudo.gateway.contract;

import com.estudo.notification.grpc.NotificationProto.ListNotificationsRequest;
import com.estudo.notification.grpc.NotificationProto.ListNotificationsResponse;
import com.estudo.notification.grpc.NotificationProto.NotificationRecord;
import com.estudo.notification.grpc.NotificationServiceGrpc;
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
 * Teste de contrato gateway -> notification (Fase 11 / task 11).
 *
 * Servidor gRPC fake em localhost + client stub do gateway + validacao do
 * descritor do notification.proto (copia do gateway). Cobre o RPC consumido pelo
 * NotificationAdapter: ListNotifications. Mudar o notification.proto quebra
 * estes testes.
 */
class GatewayToNotificationContractTest {

    private Server server;
    private ManagedChannel channel;
    private NotificationServiceGrpc.NotificationServiceBlockingStub stub;
    private FakeNotificationServer fake;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeNotificationServer();
        server = ServerBuilder.forPort(0).addService(fake).build();
        server.start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort())
                .usePlaintext().build();
        stub = NotificationServiceGrpc.newBlockingStub(channel);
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
    void listNotificationsRespeitaContrato() {
        ListNotificationsResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listNotifications(ListNotificationsRequest.newBuilder().setLimit(10).build());

        assertEquals(1, response.getNotificationsList().size());
        NotificationRecord record = response.getNotificationsList().get(0);
        assertEquals(1L, record.getId());
        assertEquals("order.confirmed", record.getEventType());
        assertEquals("SENT", record.getStatus());
        assertEquals(10, fake.lastLimit);
    }

    @Test
    void protoNotificationTemContratoEstavel() {
        assertField(NotificationRecord.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(NotificationRecord.getDescriptor(), "event_type", 2, FieldDescriptor.Type.STRING);
        assertField(NotificationRecord.getDescriptor(), "payload", 3, FieldDescriptor.Type.STRING);
        assertField(NotificationRecord.getDescriptor(), "status", 4, FieldDescriptor.Type.STRING);
        assertField(NotificationRecord.getDescriptor(), "sent_at", 5, FieldDescriptor.Type.STRING);

        assertField(ListNotificationsRequest.getDescriptor(), "limit", 1, FieldDescriptor.Type.INT32);
        assertField(ListNotificationsResponse.getDescriptor(), "notifications", 1, FieldDescriptor.Type.MESSAGE);
    }

    /** Stub do notification-service que registra o ultimo limit e devolve 1 registro. */
    static class FakeNotificationServer extends NotificationServiceGrpc.NotificationServiceImplBase {
        int lastLimit;

        @Override
        public void listNotifications(ListNotificationsRequest request,
                                      StreamObserver<ListNotificationsResponse> observer) {
            lastLimit = request.getLimit();
            observer.onNext(ListNotificationsResponse.newBuilder()
                    .addNotifications(NotificationRecord.newBuilder().setId(1)
                            .setEventType("order.confirmed").setPayload("{}")
                            .setStatus("SENT").setSentAt("2026-12-21T00:00:00Z").build())
                    .build());
            observer.onCompleted();
        }
    }
}