package com.estudo.order.contract;

import com.estudo.order.contract.OrderToCatalogContractTest;
import com.estudo.order.grpc.OrderProto.CreateOrderRequest;
import com.estudo.order.grpc.OrderProto.CreateOrderResponse;
import com.estudo.order.grpc.OrderProto.GetOrderRequest;
import com.estudo.order.grpc.OrderProto.GetOrderResponse;
import com.estudo.order.grpc.OrderProto.ListOrdersRequest;
import com.estudo.order.grpc.OrderProto.ListOrdersResponse;
import com.estudo.order.grpc.OrderProto.Order;
import com.estudo.order.grpc.OrderProto.OrderItem;
import com.estudo.order.grpc.OrderServiceGrpc;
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
 * Teste de contrato do order-service como SERVIDOR (Fase 5 / Task 04,
 * D-004 opcao (b)). Cobre o contrato do checkout: CreateOrder (o gateway
 * orquestra cart GetCart -> order CreateOrder -> cart ClearCart), alem de
 * GetOrder/ListOrders. Integracao real (servidor localhost + client stub) +
 * validacao do descritor do .proto. Mudar o order.proto quebra estes testes.
 */
class OrderServerContractTest {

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
                        .setUserId(1)
                        .addItems(OrderItem.newBuilder()
                                .setProductId(3).setName("Mouse sem fio v2")
                                .setQuantity(1).setUnitPrice(79.90).build())
                        .build());
        assertNotNull(response.getOrder());
        assertEquals(1, response.getOrder().getUserId());
        assertEquals("PENDING", response.getOrder().getStatus());
        assertEquals(1, response.getOrder().getItemsCount());
        assertEquals(3, response.getOrder().getItemsList().get(0).getProductId());
        assertEquals(79.90, response.getOrder().getItemsList().get(0).getUnitPrice());
        assertEquals(79.90, response.getOrder().getTotal());
        // o servidor recebeu exatamente o payload serializado pelo cliente
        assertNotNull(fake.lastCreate);
        assertEquals(1, fake.lastCreate.getUserId());
        assertEquals(1, fake.lastCreate.getItemsCount());
        assertEquals(3, fake.lastCreate.getItemsList().get(0).getProductId());
    }

    @Test
    void getOrderRespeitaContrato() {
        GetOrderResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getOrder(GetOrderRequest.newBuilder().setOrderId(42).build());
        assertNotNull(response.getOrder());
        assertEquals(42, response.getOrder().getId());
        assertNotNull(fake.lastGet);
        assertEquals(42, fake.lastGet.getOrderId());
    }

    @Test
    void listOrdersRespeitaContrato() {
        ListOrdersResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listOrders(ListOrdersRequest.newBuilder().setUserId(1).build());
        assertEquals(1, response.getOrdersCount());
        assertEquals(42, response.getOrdersList().get(0).getId());
        assertNotNull(fake.lastList);
        assertEquals(1, fake.lastList.getUserId());
    }

    @Test
    void protoOrderTemContratoEstavel() {
        Descriptor createReq = CreateOrderRequest.getDescriptor();
        OrderToCatalogContractTest.assertField(createReq, "user_id", 1, FieldDescriptor.Type.INT64);
        assertRepeatedField(createReq, "items", 2);

        Descriptor createRes = CreateOrderResponse.getDescriptor();
        OrderToCatalogContractTest.assertField(createRes, "order", 1, FieldDescriptor.Type.MESSAGE);

        Descriptor order = Order.getDescriptor();
        OrderToCatalogContractTest.assertField(order, "id", 1, FieldDescriptor.Type.INT64);
        OrderToCatalogContractTest.assertField(order, "user_id", 2, FieldDescriptor.Type.INT64);
        OrderToCatalogContractTest.assertField(order, "status", 3, FieldDescriptor.Type.STRING);
        OrderToCatalogContractTest.assertField(order, "created_at", 4, FieldDescriptor.Type.STRING);
        assertRepeatedField(order, "items", 5);
        OrderToCatalogContractTest.assertField(order, "total", 6, FieldDescriptor.Type.DOUBLE);

        Descriptor item = OrderItem.getDescriptor();
        OrderToCatalogContractTest.assertField(item, "product_id", 1, FieldDescriptor.Type.INT64);
        OrderToCatalogContractTest.assertField(item, "name", 2, FieldDescriptor.Type.STRING);
        OrderToCatalogContractTest.assertField(item, "quantity", 3, FieldDescriptor.Type.INT32);
        OrderToCatalogContractTest.assertField(item, "unit_price", 4, FieldDescriptor.Type.DOUBLE);

        Descriptor getReq = GetOrderRequest.getDescriptor();
        OrderToCatalogContractTest.assertField(getReq, "order_id", 1, FieldDescriptor.Type.INT64);

        Descriptor listReq = ListOrdersRequest.getDescriptor();
        OrderToCatalogContractTest.assertField(listReq, "user_id", 1, FieldDescriptor.Type.INT64);
    }

    static void assertRepeatedField(Descriptor message, String name, int number) {
        FieldDescriptor field = message.findFieldByName(name);
        assertNotNull(field, "campo ausente no .proto: " + name + " (" + message.getName() + ")");
        assertEquals(number, field.getNumber(), "field number de " + name);
        assertEquals(FieldDescriptor.Type.MESSAGE, field.getType(), "field type de " + name);
        assertTrue(field.isRepeated(), "campo " + name + " deve ser repeated");
    }

    /** Stub do order-service que registra a ultima requisicao. */
    static class FakeOrderServer extends OrderServiceGrpc.OrderServiceImplBase {
        CreateOrderRequest lastCreate;
        GetOrderRequest lastGet;
        ListOrdersRequest lastList;

        @Override
        public void createOrder(CreateOrderRequest request, StreamObserver<CreateOrderResponse> observer) {
            lastCreate = request;
            double total = request.getItemsList().stream()
                    .mapToDouble(i -> i.getUnitPrice() * i.getQuantity()).sum();
            observer.onNext(CreateOrderResponse.newBuilder()
                    .setOrder(Order.newBuilder()
                            .setId(42).setUserId(request.getUserId()).setStatus("PENDING")
                            .setCreatedAt("2026-12-16T00:00:00Z")
                            .addAllItems(request.getItemsList()).setTotal(total)
                            .build())
                    .build());
            observer.onCompleted();
        }

        @Override
        public void getOrder(GetOrderRequest request, StreamObserver<GetOrderResponse> observer) {
            lastGet = request;
            observer.onNext(GetOrderResponse.newBuilder()
                    .setOrder(Order.newBuilder().setId(request.getOrderId()).setUserId(1)
                            .setStatus("CONFIRMED").setCreatedAt("2026-12-16T00:00:00Z")
                            .setTotal(79.90).build())
                    .build());
            observer.onCompleted();
        }

        @Override
        public void listOrders(ListOrdersRequest request, StreamObserver<ListOrdersResponse> observer) {
            lastList = request;
            observer.onNext(ListOrdersResponse.newBuilder()
                    .addOrders(Order.newBuilder().setId(42).setUserId(request.getUserId())
                            .setStatus("CONFIRMED").setCreatedAt("2026-12-16T00:00:00Z")
                            .setTotal(79.90).build())
                    .build());
            observer.onCompleted();
        }
    }
}