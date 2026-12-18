package com.estudo.order.grpc;

import com.estudo.order.grpc.OrderProto.CancelOrderRequest;
import com.estudo.order.grpc.OrderProto.CancelOrderResponse;
import com.estudo.order.grpc.OrderProto.ConfirmOrderRequest;
import com.estudo.order.grpc.OrderProto.ConfirmOrderResponse;
import com.estudo.order.grpc.OrderProto.CreateOrderRequest;
import com.estudo.order.grpc.OrderProto.CreateOrderResponse;
import com.estudo.order.grpc.OrderProto.GetOrderRequest;
import com.estudo.order.grpc.OrderProto.GetOrderResponse;
import com.estudo.order.grpc.OrderProto.ListAllOrdersRequest;
import com.estudo.order.grpc.OrderProto.ListAllOrdersResponse;
import com.estudo.order.grpc.OrderProto.ListOrdersRequest;
import com.estudo.order.grpc.OrderProto.ListOrdersResponse;
import com.estudo.order.grpc.OrderProto.Order;
import com.estudo.order.grpc.OrderServiceGrpc;
import com.estudo.order.service.OrderService;
import com.estudo.order.service.OrderService.ItemView;
import com.estudo.order.service.OrderService.OrderView;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Endpoint gRPC do order-service (CreateOrder/GetOrder/ListOrders/ListAllOrders/ConfirmOrder/CancelOrder). */
@GrpcService
public class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase {

    private final OrderService orderService;

    public OrderGrpcService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    public void createOrder(CreateOrderRequest request, StreamObserver<CreateOrderResponse> observer) {
        try {
            List<ItemView> items = request.getItemsList().stream()
                    .map(i -> new ItemView(i.getProductId(), i.getName(), i.getQuantity(),
                            BigDecimal.valueOf(i.getUnitPrice())))
                    .toList();
            observer.onNext(CreateOrderResponse.newBuilder()
                    .setOrder(toProto(orderService.create(request.getUserId(), items))).build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getOrder(GetOrderRequest request, StreamObserver<GetOrderResponse> observer) {
        try {
            observer.onNext(GetOrderResponse.newBuilder()
                    .setOrder(toProto(orderService.get(request.getOrderId()))).build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void listOrders(ListOrdersRequest request, StreamObserver<ListOrdersResponse> observer) {
        try {
            ListOrdersResponse.Builder builder = ListOrdersResponse.newBuilder();
            for (OrderView view : orderService.listByUser(request.getUserId())) {
                builder.addOrders(toProto(view));
            }
            observer.onNext(builder.build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void listAllOrders(ListAllOrdersRequest request, StreamObserver<ListAllOrdersResponse> observer) {
        try {
            ListAllOrdersResponse.Builder builder = ListAllOrdersResponse.newBuilder();
            for (OrderView view : orderService.listAll()) {
                builder.addOrders(toProto(view));
            }
            observer.onNext(builder.build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void confirmOrder(ConfirmOrderRequest request, StreamObserver<ConfirmOrderResponse> observer) {
        try {
            observer.onNext(ConfirmOrderResponse.newBuilder()
                    .setOrder(toProto(orderService.confirm(request.getOrderId()))).build());
            observer.onCompleted();
        } catch (IllegalStateException e) {
            observer.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void cancelOrder(CancelOrderRequest request, StreamObserver<CancelOrderResponse> observer) {
        try {
            observer.onNext(CancelOrderResponse.newBuilder()
                    .setOrder(toProto(orderService.cancel(request.getOrderId()))).build());
            observer.onCompleted();
        } catch (IllegalStateException e) {
            observer.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private Order toProto(OrderView view) {
        Order.Builder builder = Order.newBuilder()
                .setId(view.id())
                .setUserId(view.userId())
                .setStatus(view.status())
                .setCreatedAt(view.createdAt().toString())
                .setTotal(view.total().doubleValue());
        for (ItemView item : view.items()) {
            builder.addItems(OrderProto.OrderItem.newBuilder()
                    .setProductId(item.productId())
                    .setName(item.name())
                    .setQuantity(item.quantity())
                    .setUnitPrice(item.unitPrice().doubleValue())
                    .build());
        }
        return builder.build();
    }
}