package com.estudo.gateway.contract;

import com.estudo.order.grpc.OrderProto.CreateOrderRequest;
import com.estudo.order.grpc.OrderProto.CreateOrderResponse;
import com.estudo.order.grpc.OrderProto.GetOrderRequest;
import com.estudo.order.grpc.OrderProto.GetOrderResponse;
import com.estudo.order.grpc.OrderProto.ListAllOrdersRequest;
import com.estudo.order.grpc.OrderProto.ListAllOrdersResponse;
import com.estudo.order.grpc.OrderProto.ListOrdersRequest;
import com.estudo.order.grpc.OrderProto.ListOrdersResponse;
import com.estudo.order.grpc.OrderProto.Order;
import com.estudo.order.grpc.OrderProto.OrderItem;
import com.estudo.order.grpc.OrderServiceGrpc;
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
 * Teste de contrato gateway -> order (Fase 11 / task 11).
 *
 * Servidor gRPC fake em localhost + client stub do gateway + validacao do
 * descritor do order.proto (copia do gateway). Cobre os RPCs consumidos pelo
 * OrderAdapter: CreateOrder (checkout), ListOrders, GetOrder e ListAllOrders
 * (area admin). Mudar o order.proto quebra estes testes.
 */
class GatewayToOrderContractTest {

    private Server server;
    private ManagedChannel channel;
    private OrderServiceGrpc.OrderServiceBlockingStub stub;
    private FakeOrderServer fake;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeOrderServer();
        server = ServerBuilder.forPort(0).addService(fake).build();
        server.start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort())
                .usePlaintext().build();
        stub = OrderServiceGrpc.newBlockingStub(channel);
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
    void createOrderRespeitaContrato() {
        CreateOrderResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .createOrder(CreateOrderRequest.newBuilder()
                        .setUserId(7)
                        .addItems(OrderItem.newBuilder().setProductId(3).setName("Teclado")
                                .setQuantity(2).setUnitPrice(199.90).build())
                        .build());

        assertNotNull(response.getOrder());
        assertEquals(7, response.getOrder().getUserId());
        assertEquals("CONFIRMED", response.getOrder().getStatus());
        assertEquals(1, response.getOrder().getItemsList().size());
        assertEquals(399.80, response.getOrder().getTotal());
        assertEquals(7, fake.lastCreateUserId);
        assertEquals(1, fake.lastCreateItems);
    }

    @Test
    void listOrdersRespeitaContrato() {
        ListOrdersResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listOrders(ListOrdersRequest.newBuilder().setUserId(7).build());

        assertEquals(1, response.getOrdersList().size());
        assertEquals(7, response.getOrdersList().get(0).getUserId());
        assertEquals(7, fake.lastListUserId);
    }

    @Test
    void getOrderRespeitaContrato() {
        GetOrderResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getOrder(GetOrderRequest.newBuilder().setOrderId(42).build());

        assertNotNull(response.getOrder());
        assertEquals(42, response.getOrder().getId());
        assertEquals(42, fake.lastGetOrderId);
    }

    @Test
    void listAllOrdersRespeitaContrato() {
        ListAllOrdersResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listAllOrders(ListAllOrdersRequest.newBuilder().build());

        assertEquals(1, response.getOrdersList().size());
        assertEquals(42, response.getOrdersList().get(0).getId());
    }

    @Test
    void protoOrderTemContratoEstavel() {
        assertField(OrderItem.getDescriptor(), "product_id", 1, FieldDescriptor.Type.INT64);
        assertField(OrderItem.getDescriptor(), "name", 2, FieldDescriptor.Type.STRING);
        assertField(OrderItem.getDescriptor(), "quantity", 3, FieldDescriptor.Type.INT32);
        assertField(OrderItem.getDescriptor(), "unit_price", 4, FieldDescriptor.Type.DOUBLE);

        assertField(Order.getDescriptor(), "id", 1, FieldDescriptor.Type.INT64);
        assertField(Order.getDescriptor(), "user_id", 2, FieldDescriptor.Type.INT64);
        assertField(Order.getDescriptor(), "status", 3, FieldDescriptor.Type.STRING);
        assertField(Order.getDescriptor(), "created_at", 4, FieldDescriptor.Type.STRING);
        assertField(Order.getDescriptor(), "items", 5, FieldDescriptor.Type.MESSAGE);
        assertField(Order.getDescriptor(), "total", 6, FieldDescriptor.Type.DOUBLE);

        assertField(CreateOrderRequest.getDescriptor(), "user_id", 1, FieldDescriptor.Type.INT64);
        assertField(CreateOrderRequest.getDescriptor(), "items", 2, FieldDescriptor.Type.MESSAGE);
        assertField(CreateOrderResponse.getDescriptor(), "order", 1, FieldDescriptor.Type.MESSAGE);

        assertField(GetOrderRequest.getDescriptor(), "order_id", 1, FieldDescriptor.Type.INT64);
        assertField(GetOrderResponse.getDescriptor(), "order", 1, FieldDescriptor.Type.MESSAGE);

        assertField(ListOrdersRequest.getDescriptor(), "user_id", 1, FieldDescriptor.Type.INT64);
        assertField(ListOrdersResponse.getDescriptor(), "orders", 1, FieldDescriptor.Type.MESSAGE);

        assertField(ListAllOrdersResponse.getDescriptor(), "orders", 1, FieldDescriptor.Type.MESSAGE);
    }

    /** Stub do order-service que registra a ultima requisicao de cada RPC. */
    static class FakeOrderServer extends OrderServiceGrpc.OrderServiceImplBase {
        long lastCreateUserId;
        int lastCreateItems;
        long lastListUserId;
        long lastGetOrderId;

        private Order order(long id, long userId, String status, double total) {
            return Order.newBuilder().setId(id).setUserId(userId).setStatus(status)
                    .setCreatedAt("2026-12-21T00:00:00Z")
                    .addItems(OrderItem.newBuilder().setProductId(3).setName("Teclado")
                            .setQuantity(2).setUnitPrice(199.90).build())
                    .setTotal(total).build();
        }

        @Override
        public void createOrder(CreateOrderRequest request, StreamObserver<CreateOrderResponse> observer) {
            lastCreateUserId = request.getUserId();
            lastCreateItems = request.getItemsList().size();
            double total = request.getItemsList().stream()
                    .mapToDouble(i -> i.getQuantity() * i.getUnitPrice()).sum();
            observer.onNext(CreateOrderResponse.newBuilder()
                    .setOrder(order(42, request.getUserId(), "CONFIRMED", total)).build());
            observer.onCompleted();
        }

        @Override
        public void listOrders(ListOrdersRequest request, StreamObserver<ListOrdersResponse> observer) {
            lastListUserId = request.getUserId();
            observer.onNext(ListOrdersResponse.newBuilder()
                    .addOrders(order(42, request.getUserId(), "CONFIRMED", 399.80)).build());
            observer.onCompleted();
        }

        @Override
        public void getOrder(GetOrderRequest request, StreamObserver<GetOrderResponse> observer) {
            lastGetOrderId = request.getOrderId();
            observer.onNext(GetOrderResponse.newBuilder()
                    .setOrder(order(request.getOrderId(), 7, "CONFIRMED", 399.80)).build());
            observer.onCompleted();
        }

        @Override
        public void listAllOrders(ListAllOrdersRequest request, StreamObserver<ListAllOrdersResponse> observer) {
            observer.onNext(ListAllOrdersResponse.newBuilder()
                    .addOrders(order(42, 7, "CONFIRMED", 399.80)).build());
            observer.onCompleted();
        }
    }
}