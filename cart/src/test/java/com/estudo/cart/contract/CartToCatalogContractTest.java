package com.estudo.cart.contract;

import com.estudo.catalog.grpc.CatalogProto.GetProductRequest;
import com.estudo.catalog.grpc.CatalogProto.GetProductResponse;
import com.estudo.catalog.grpc.CatalogProto.Product;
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

/**
 * Teste de contrato cart -> catalog (Fase 11 / task 11).
 *
 * Mesma estrategia das tasks de contrato da Fase 5 (D-004 opcao (b)): servidor
 * gRPC fake em localhost + client stub do cart + validacao do descritor do
 * .proto (nomes/numbers/tipos dos campos). Cobre o RPC que o AddItem consome
 * para o snapshot de nome/preco: GetProduct. Mudar o catalog.proto (copia do
 * cart) quebra estes testes.
 */
class CartToCatalogContractTest {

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
    void getProductRespeitaContratoSnapshot() {
        // o cart chama GetProduct no AddItem para snapshot de nome/preco
        GetProductResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getProduct(GetProductRequest.newBuilder().setId(3).build());

        assertNotNull(response.getProduct());
        assertEquals(3, response.getProduct().getId());
        assertEquals("Teclado Mecanico", response.getProduct().getName());
        assertEquals(199.90, response.getProduct().getPrice());
        // o servidor recebeu exatamente o payload serializado pelo cliente
        assertEquals(3, fake.lastGetId);
    }

    @Test
    void protoGetProductTemContratoEstavel() {
        Descriptor req = GetProductRequest.getDescriptor();
        assertField(req, "id", 1, FieldDescriptor.Type.INT64);

        Descriptor res = GetProductResponse.getDescriptor();
        assertField(res, "product", 1, FieldDescriptor.Type.MESSAGE);

        Descriptor product = Product.getDescriptor();
        assertField(product, "id", 1, FieldDescriptor.Type.INT64);
        assertField(product, "name", 2, FieldDescriptor.Type.STRING);
        assertField(product, "description", 3, FieldDescriptor.Type.STRING);
        assertField(product, "price", 4, FieldDescriptor.Type.DOUBLE);
        assertField(product, "category", 5, FieldDescriptor.Type.STRING);
        assertField(product, "stock", 6, FieldDescriptor.Type.INT32);
    }

    static void assertField(Descriptor message, String name, int number, FieldDescriptor.Type type) {
        FieldDescriptor field = message.findFieldByName(name);
        assertNotNull(field, "campo ausente no .proto: " + name + " (" + message.getName() + ")");
        assertEquals(number, field.getNumber(), "field number de " + name);
        assertEquals(type, field.getType(), "field type de " + name);
    }

    /** Stub do catalog-service que devolve um produto fixo (snapshot do AddItem). */
    static class FakeCatalogServer extends CatalogServiceGrpc.CatalogServiceImplBase {
        long lastGetId;

        @Override
        public void getProduct(GetProductRequest request, StreamObserver<GetProductResponse> observer) {
            lastGetId = request.getId();
            observer.onNext(GetProductResponse.newBuilder()
                    .setProduct(Product.newBuilder()
                            .setId(request.getId())
                            .setName("Teclado Mecanico")
                            .setDescription("snapshot de teste")
                            .setPrice(199.90)
                            .setCategory("perifericos")
                            .setStock(10)
                            .build())
                    .build());
            observer.onCompleted();
        }
    }
}