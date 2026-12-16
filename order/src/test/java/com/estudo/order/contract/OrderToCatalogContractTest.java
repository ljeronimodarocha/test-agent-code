package com.estudo.order.contract;

import com.estudo.catalog.grpc.CatalogProto.ReleaseStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReleaseStockResponse;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockResponse;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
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

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste de contrato order -> catalog (Fase 5 / Task 04, D-004 opcao (b)).
 *
 * Estrategia: integracao real (servidor gRPC em localhost + client stub do
 * order) + validacao do descritor do .proto (nomes/numbers/tipos dos campos).
 * Cobre ReserveStock e ReleaseStock (saga, ADR-006). Mudar o catalog.proto
 * (renomear/trocar tipo/numero de campo) quebra estes testes.
 */
class OrderToCatalogContractTest {

    private Server server;
    private ManagedChannel channel;
    private CatalogServiceGrpc.CatalogServiceBlockingStub stub;
    private FakeCatalogServer fake;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeCatalogServer();
        server = ServerBuilder.forPort(0).addService(fake).build();
        server.start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort())
                .usePlaintext().build();
        stub = CatalogServiceGrpc.newBlockingStub(channel);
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
    void reserveStockRespeitaContrato() {
        ReserveStockResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .reserveStock(ReserveStockRequest.newBuilder()
                        .setProductId(3).setQuantity(2).build());
        assertTrue(response.getReserved());
        assertEquals(3, response.getProductId());
        assertEquals(2, response.getQuantity());
        // o servidor recebeu exatamente o payload que o cliente serializou
        assertNotNull(fake.lastReserve);
        assertEquals(3, fake.lastReserve.getProductId());
        assertEquals(2, fake.lastReserve.getQuantity());
    }

    @Test
    void releaseStockRespeitaContrato() {
        ReleaseStockResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .releaseStock(ReleaseStockRequest.newBuilder()
                        .setProductId(3).setQuantity(2).build());
        assertTrue(response.getReleased());
        assertEquals(3, response.getProductId());
        assertEquals(2, response.getQuantity());
        assertNotNull(fake.lastRelease);
        assertEquals(3, fake.lastRelease.getProductId());
        assertEquals(2, fake.lastRelease.getQuantity());
    }

    @Test
    void protoReserveReleaseTemContratoEstavel() {
        Descriptor reserveReq = ReserveStockRequest.getDescriptor();
        assertField(reserveReq, "product_id", 1, FieldDescriptor.Type.INT64);
        assertField(reserveReq, "quantity", 2, FieldDescriptor.Type.INT32);

        Descriptor reserveRes = ReserveStockResponse.getDescriptor();
        assertField(reserveRes, "reserved", 1, FieldDescriptor.Type.BOOL);
        assertField(reserveRes, "product_id", 2, FieldDescriptor.Type.INT64);
        assertField(reserveRes, "quantity", 3, FieldDescriptor.Type.INT32);

        Descriptor releaseReq = ReleaseStockRequest.getDescriptor();
        assertField(releaseReq, "product_id", 1, FieldDescriptor.Type.INT64);
        assertField(releaseReq, "quantity", 2, FieldDescriptor.Type.INT32);

        Descriptor releaseRes = ReleaseStockResponse.getDescriptor();
        assertField(releaseRes, "released", 1, FieldDescriptor.Type.BOOL);
        assertField(releaseRes, "product_id", 2, FieldDescriptor.Type.INT64);
        assertField(releaseRes, "quantity", 3, FieldDescriptor.Type.INT32);
    }

    static void assertField(Descriptor message, String name, int number, FieldDescriptor.Type type) {
        FieldDescriptor field = message.findFieldByName(name);
        assertNotNull(field, "campo ausente no .proto: " + name + " (" + message.getName() + ")");
        assertEquals(number, field.getNumber(), "field number de " + name);
        assertEquals(type, field.getType(), "field type de " + name);
    }

    /** Stub do catalog-service que registra a ultima requisicao de reserve/release. */
    static class FakeCatalogServer extends CatalogServiceGrpc.CatalogServiceImplBase {
        ReserveStockRequest lastReserve;
        ReleaseStockRequest lastRelease;

        @Override
        public void reserveStock(ReserveStockRequest request, StreamObserver<ReserveStockResponse> observer) {
            lastReserve = request;
            observer.onNext(ReserveStockResponse.newBuilder()
                    .setReserved(true)
                    .setProductId(request.getProductId())
                    .setQuantity(request.getQuantity())
                    .build());
            observer.onCompleted();
        }

        @Override
        public void releaseStock(ReleaseStockRequest request, StreamObserver<ReleaseStockResponse> observer) {
            lastRelease = request;
            observer.onNext(ReleaseStockResponse.newBuilder()
                    .setReleased(true)
                    .setProductId(request.getProductId())
                    .setQuantity(request.getQuantity())
                    .build());
            observer.onCompleted();
        }
    }
}