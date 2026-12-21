package com.estudo.gateway.contract;

import com.estudo.cart.grpc.CartProto.AddItemRequest;
import com.estudo.cart.grpc.CartProto.Cart;
import com.estudo.cart.grpc.CartProto.CartItem;
import com.estudo.cart.grpc.CartProto.CartResponse;
import com.estudo.cart.grpc.CartProto.ClearCartRequest;
import com.estudo.cart.grpc.CartProto.GetCartRequest;
import com.estudo.cart.grpc.CartProto.GetCartResponse;
import com.estudo.cart.grpc.CartProto.RemoveItemRequest;
import com.estudo.cart.grpc.CartServiceGrpc;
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

/**
 * Teste de contrato gateway -> cart (Fase 11 / task 11).
 *
 * Servidor gRPC fake em localhost + client stub do gateway + validacao do
 * descritor do cart.proto (copia do gateway). Cobre os RPCs consumidos pelo
 * CartAdapter: GetCart, AddItem, RemoveItem e ClearCart. Mudar o cart.proto
 * quebra estes testes.
 */
class GatewayToCartContractTest {

    private Server server;
    private ManagedChannel channel;
    private CartServiceGrpc.CartServiceBlockingStub stub;
    private FakeCartServer fake;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeCartServer();
        server = ServerBuilder.forPort(0).addService(fake).build();
        server.start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort())
                .usePlaintext().build();
        stub = CartServiceGrpc.newBlockingStub(channel);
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
    void getCartRespeitaContrato() {
        GetCartResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getCart(GetCartRequest.newBuilder().setUserId(7).build());

        assertNotNull(response.getCart());
        assertEquals(7, response.getCart().getUserId());
        assertEquals(7, fake.lastGetUserId);
    }

    @Test
    void addItemRespeitaContrato() {
        CartResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .addItem(AddItemRequest.newBuilder()
                        .setUserId(7).setProductId(3).setQuantity(2).build());

        assertNotNull(response.getCart());
        assertEquals(1, response.getCart().getItemsList().size());
        assertEquals(3, response.getCart().getItemsList().get(0).getProductId());
        assertEquals(7, fake.lastAddUserId);
        assertEquals(3, fake.lastAddProductId);
        assertEquals(2, fake.lastAddQuantity);
    }

    @Test
    void removeItemRespeitaContrato() {
        CartResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .removeItem(RemoveItemRequest.newBuilder().setUserId(7).setProductId(3).build());

        assertNotNull(response.getCart());
        assertEquals(7, fake.lastRemoveUserId);
        assertEquals(3, fake.lastRemoveProductId);
    }

    @Test
    void clearCartRespeitaContrato() {
        CartResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .clearCart(ClearCartRequest.newBuilder().setUserId(7).build());

        assertNotNull(response.getCart());
        assertEquals(0, response.getCart().getItemsList().size());
        assertEquals(7, fake.lastClearUserId);
    }

    @Test
    void protoCartTemContratoEstavel() {
        assertField(CartItem.getDescriptor(), "product_id", 1, FieldDescriptor.Type.INT64);
        assertField(CartItem.getDescriptor(), "name", 2, FieldDescriptor.Type.STRING);
        assertField(CartItem.getDescriptor(), "quantity", 3, FieldDescriptor.Type.INT32);
        assertField(CartItem.getDescriptor(), "unit_price", 4, FieldDescriptor.Type.DOUBLE);

        assertField(Cart.getDescriptor(), "cart_id", 1, FieldDescriptor.Type.INT64);
        assertField(Cart.getDescriptor(), "user_id", 2, FieldDescriptor.Type.INT64);
        assertField(Cart.getDescriptor(), "items", 3, FieldDescriptor.Type.MESSAGE);
        assertField(Cart.getDescriptor(), "total", 4, FieldDescriptor.Type.DOUBLE);

        assertField(GetCartRequest.getDescriptor(), "user_id", 1, FieldDescriptor.Type.INT64);
        assertField(GetCartResponse.getDescriptor(), "cart", 1, FieldDescriptor.Type.MESSAGE);

        assertField(AddItemRequest.getDescriptor(), "user_id", 1, FieldDescriptor.Type.INT64);
        assertField(AddItemRequest.getDescriptor(), "product_id", 2, FieldDescriptor.Type.INT64);
        assertField(AddItemRequest.getDescriptor(), "quantity", 3, FieldDescriptor.Type.INT32);
        assertField(CartResponse.getDescriptor(), "cart", 1, FieldDescriptor.Type.MESSAGE);

        assertField(RemoveItemRequest.getDescriptor(), "user_id", 1, FieldDescriptor.Type.INT64);
        assertField(RemoveItemRequest.getDescriptor(), "product_id", 2, FieldDescriptor.Type.INT64);

        assertField(ClearCartRequest.getDescriptor(), "user_id", 1, FieldDescriptor.Type.INT64);
    }

    /** Stub do cart-service que registra a ultima requisicao de cada RPC. */
    static class FakeCartServer extends CartServiceGrpc.CartServiceImplBase {
        long lastGetUserId;
        long lastAddUserId;
        long lastAddProductId;
        int lastAddQuantity;
        long lastRemoveUserId;
        long lastRemoveProductId;
        long lastClearUserId;

        @Override
        public void getCart(GetCartRequest request, StreamObserver<GetCartResponse> observer) {
            lastGetUserId = request.getUserId();
            observer.onNext(GetCartResponse.newBuilder()
                    .setCart(Cart.newBuilder().setCartId(1).setUserId(request.getUserId())
                            .addItems(CartItem.newBuilder().setProductId(3).setName("Teclado")
                                    .setQuantity(1).setUnitPrice(199.90).build())
                            .setTotal(199.90).build())
                    .build());
            observer.onCompleted();
        }

        @Override
        public void addItem(AddItemRequest request, StreamObserver<CartResponse> observer) {
            lastAddUserId = request.getUserId();
            lastAddProductId = request.getProductId();
            lastAddQuantity = request.getQuantity();
            observer.onNext(CartResponse.newBuilder()
                    .setCart(Cart.newBuilder().setCartId(1).setUserId(request.getUserId())
                            .addItems(CartItem.newBuilder().setProductId(request.getProductId())
                                    .setName("Teclado").setQuantity(request.getQuantity())
                                    .setUnitPrice(199.90).build())
                            .setTotal(199.90 * request.getQuantity()).build())
                    .build());
            observer.onCompleted();
        }

        @Override
        public void removeItem(RemoveItemRequest request, StreamObserver<CartResponse> observer) {
            lastRemoveUserId = request.getUserId();
            lastRemoveProductId = request.getProductId();
            observer.onNext(CartResponse.newBuilder()
                    .setCart(Cart.newBuilder().setCartId(1).setUserId(request.getUserId())
                            .setTotal(0).build())
                    .build());
            observer.onCompleted();
        }

        @Override
        public void clearCart(ClearCartRequest request, StreamObserver<CartResponse> observer) {
            lastClearUserId = request.getUserId();
            observer.onNext(CartResponse.newBuilder()
                    .setCart(Cart.newBuilder().setCartId(1).setUserId(request.getUserId())
                            .setTotal(0).build())
                    .build());
            observer.onCompleted();
        }
    }
}