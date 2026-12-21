package com.estudo.gateway.contract;

import com.estudo.catalog.grpc.CatalogProto.CreateProductRequest;
import com.estudo.catalog.grpc.CatalogProto.CreateProductResponse;
import com.estudo.catalog.grpc.CatalogProto.DeleteProductRequest;
import com.estudo.catalog.grpc.CatalogProto.DeleteProductResponse;
import com.estudo.catalog.grpc.CatalogProto.GetProductRequest;
import com.estudo.catalog.grpc.CatalogProto.GetProductResponse;
import com.estudo.catalog.grpc.CatalogProto.ListProductsRequest;
import com.estudo.catalog.grpc.CatalogProto.ListProductsResponse;
import com.estudo.catalog.grpc.CatalogProto.Product;
import com.estudo.catalog.grpc.CatalogProto.UpdateProductRequest;
import com.estudo.catalog.grpc.CatalogProto.UpdateProductResponse;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste de contrato gateway -> catalog (Fase 11 / task 11).
 *
 * Servidor gRPC fake em localhost + client stub do gateway + validacao do
 * descritor do catalog.proto (copia do gateway). Cobre os RPCs consumidos pelo
 * CatalogAdapter: ListProducts, GetProduct, CreateProduct, UpdateProduct e
 * DeleteProduct. Mudar o catalog.proto quebra estes testes.
 */
class GatewayToCatalogContractTest {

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
    void listProductsRespeitaContrato() {
        ListProductsResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listProducts(ListProductsRequest.newBuilder().setPage(0).setPageSize(100).build());

        assertEquals(1, response.getProductsList().size());
        assertEquals(0, response.getPage());
        assertEquals(100, response.getPageSize());
        assertEquals(1, response.getTotal());
        assertEquals("Teclado Mecanico", response.getProductsList().get(0).getName());
        assertEquals(0, fake.lastListPage);
        assertEquals(100, fake.lastListPageSize);
    }

    @Test
    void getProductRespeitaContrato() {
        GetProductResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getProduct(GetProductRequest.newBuilder().setId(3).build());

        assertNotNull(response.getProduct());
        assertEquals(3, response.getProduct().getId());
        assertEquals("Teclado Mecanico", response.getProduct().getName());
        assertEquals(3, fake.lastGetId);
    }

    @Test
    void createProductRespeitaContrato() {
        CreateProductResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .createProduct(CreateProductRequest.newBuilder()
                        .setName("Mouse").setDescription("otico").setPrice(89.90)
                        .setCategory("perifericos").setStock(5).build());

        assertNotNull(response.getProduct());
        assertEquals("Mouse", response.getProduct().getName());
        assertEquals(89.90, response.getProduct().getPrice());
        assertEquals("Mouse", fake.lastCreate.getName());
    }

    @Test
    void updateProductRespeitaContrato() {
        UpdateProductResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .updateProduct(UpdateProductRequest.newBuilder()
                        .setId(3).setName("Teclado").setDescription("mecanico")
                        .setPrice(189.90).setStock(8).build());

        assertNotNull(response.getProduct());
        assertEquals(3, response.getProduct().getId());
        assertEquals("Teclado", response.getProduct().getName());
        assertEquals(3, fake.lastUpdateId);
    }

    @Test
    void deleteProductRespeitaContrato() {
        DeleteProductResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .deleteProduct(DeleteProductRequest.newBuilder().setId(3).build());

        assertTrue(response.getDeleted());
        assertEquals(3, response.getId());
        assertEquals(3, fake.lastDeleteId);
    }

    @Test
    void protoCatalogTemContratoEstavel() {
        assertField(Product.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(Product.getDescriptor(), "name", 2, FieldDescriptor.Type.STRING);
        assertField(Product.getDescriptor(), "description", 3, FieldDescriptor.Type.STRING);
        assertField(Product.getDescriptor(), "price", 4, FieldDescriptor.Type.DOUBLE);
        assertField(Product.getDescriptor(), "category", 5, FieldDescriptor.Type.STRING);
        assertField(Product.getDescriptor(), "stock", 6, FieldDescriptor.Type.INT32);

        assertField(ListProductsRequest.getDescriptor(), "page", 1, FieldDescriptor.Type.INT32);
        assertField(ListProductsRequest.getDescriptor(), "page_size", 2, FieldDescriptor.Type.INT32);
        assertField(ListProductsResponse.getDescriptor(), "products", 1, FieldDescriptor.Type.MESSAGE);
        assertField(ListProductsResponse.getDescriptor(), "page", 2, FieldDescriptor.Type.INT32);
        assertField(ListProductsResponse.getDescriptor(), "page_size", 3, FieldDescriptor.Type.INT32);
        assertField(ListProductsResponse.getDescriptor(), "total", 4, FieldDescriptor.Type.INT32);

        assertField(GetProductRequest.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(GetProductResponse.getDescriptor(), "product", 1, FieldDescriptor.Type.MESSAGE);

        assertField(CreateProductRequest.getDescriptor(), "name", 1, FieldDescriptor.Type.STRING);
        assertField(CreateProductRequest.getDescriptor(), "description", 2, FieldDescriptor.Type.STRING);
        assertField(CreateProductRequest.getDescriptor(), "price", 3, FieldDescriptor.Type.DOUBLE);
        assertField(CreateProductRequest.getDescriptor(), "category", 4, FieldDescriptor.Type.STRING);
        assertField(CreateProductRequest.getDescriptor(), "stock", 5, FieldDescriptor.Type.INT32);
        assertField(CreateProductResponse.getDescriptor(), "product", 1, FieldDescriptor.Type.MESSAGE);

        assertField(UpdateProductRequest.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(UpdateProductRequest.getDescriptor(), "name", 2, FieldDescriptor.Type.STRING);
        assertField(UpdateProductResponse.getDescriptor(), "product", 1, FieldDescriptor.Type.MESSAGE);

        assertField(DeleteProductRequest.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(DeleteProductResponse.getDescriptor(), "deleted", 1, FieldDescriptor.Type.BOOL);
        assertField(DeleteProductResponse.getDescriptor(), "id", 2, FieldDescriptor.Type.INT64);
    }

    /** Stub do catalog-service que registra a ultima requisicao de cada RPC. */
    static class FakeCatalogServer extends CatalogServiceGrpc.CatalogServiceImplBase {
        int lastListPage;
        int lastListPageSize;
        long lastGetId;
        long lastDeleteId;
        long lastUpdateId;
        CreateProductRequest lastCreate;
        UpdateProductRequest lastUpdate;

        private Product produto(long id, String name, double price) {
            return Product.newBuilder().setId(id).setName(name).setDescription("d")
                    .setPrice(price).setCategory("perifericos").setStock(10).build();
        }

        @Override
        public void listProducts(ListProductsRequest request, StreamObserver<ListProductsResponse> observer) {
            lastListPage = request.getPage();
            lastListPageSize = request.getPageSize();
            observer.onNext(ListProductsResponse.newBuilder()
                    .addProducts(produto(3, "Teclado Mecanico", 199.90))
                    .setPage(request.getPage()).setPageSize(request.getPageSize()).setTotal(1)
                    .build());
            observer.onCompleted();
        }

        @Override
        public void getProduct(GetProductRequest request, StreamObserver<GetProductResponse> observer) {
            lastGetId = request.getId();
            observer.onNext(GetProductResponse.newBuilder()
                    .setProduct(produto(request.getId(), "Teclado Mecanico", 199.90)).build());
            observer.onCompleted();
        }

        @Override
        public void createProduct(CreateProductRequest request, StreamObserver<CreateProductResponse> observer) {
            lastCreate = request;
            observer.onNext(CreateProductResponse.newBuilder()
                    .setProduct(produto(4, request.getName(), request.getPrice())).build());
            observer.onCompleted();
        }

        @Override
        public void updateProduct(UpdateProductRequest request, StreamObserver<UpdateProductResponse> observer) {
            lastUpdate = request;
            lastUpdateId = request.getId();
            observer.onNext(UpdateProductResponse.newBuilder()
                    .setProduct(produto(request.getId(), request.getName(), request.getPrice())).build());
            observer.onCompleted();
        }

        @Override
        public void deleteProduct(DeleteProductRequest request, StreamObserver<DeleteProductResponse> observer) {
            lastDeleteId = request.getId();
            observer.onNext(DeleteProductResponse.newBuilder()
                    .setDeleted(true).setId(request.getId()).build());
            observer.onCompleted();
        }
    }
}