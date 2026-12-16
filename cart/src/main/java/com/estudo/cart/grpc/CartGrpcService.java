package com.estudo.cart.grpc;

import com.estudo.cart.grpc.CartProto.Cart;
import com.estudo.cart.grpc.CartProto.CartResponse;
import com.estudo.cart.grpc.CartProto.AddItemRequest;
import com.estudo.cart.grpc.CartProto.ClearCartRequest;
import com.estudo.cart.grpc.CartProto.CheckoutRequest;
import com.estudo.cart.grpc.CartProto.CheckoutResponse;
import com.estudo.cart.grpc.CartProto.GetCartRequest;
import com.estudo.cart.grpc.CartProto.GetCartResponse;
import com.estudo.cart.grpc.CartProto.RemoveItemRequest;
import com.estudo.cart.grpc.CartServiceGrpc;
import com.estudo.cart.service.CartService;
import com.estudo.cart.service.CartService.CartView;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

/**
 * Endpoint gRPC do cart-service (GetCart/AddItem/RemoveItem/ClearCart/Checkout).
 * AddItem consulta o catalog-service via gRPC para snapshot de nome/preço
 * (deadline por chamada, descoberta das tasks anteriores).
 */
@GrpcService
public class CartGrpcService extends CartServiceGrpc.CartServiceImplBase {

    private final CartService cartService;
    private final com.estudo.catalog.grpc.CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    public CartGrpcService(CartService cartService,
                           com.estudo.catalog.grpc.CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub) {
        this.cartService = cartService;
        this.catalogStub = catalogStub;
    }

    @Override
    public void getCart(GetCartRequest request, StreamObserver<GetCartResponse> observer) {
        try {
            observer.onNext(GetCartResponse.newBuilder().setCart(toProto(cartService.get(request.getUserId()))).build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void addItem(AddItemRequest request, StreamObserver<CartResponse> observer) {
        try {
            // snapshot do produto via catalog-service (gRPC, deadline por chamada
            // + retry com backoff em UNAVAILABLE — Fase 5 / Task 02)
            var product = GrpcRetry.call("getProduct(produto=" + request.getProductId() + ")",
                    () -> catalogStub
                            .withDeadlineAfter(CatalogClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                            .getProduct(com.estudo.catalog.grpc.CatalogProto.GetProductRequest.newBuilder()
                                    .setId(request.getProductId()).build())
                            .getProduct());
            CartView view = cartService.add(request.getUserId(), request.getProductId(),
                    product.getName(), BigDecimal.valueOf(product.getPrice()), request.getQuantity());
            observer.onNext(CartResponse.newBuilder().setCart(toProto(view)).build());
            observer.onCompleted();
        } catch (io.grpc.StatusRuntimeException e) {
            observer.onError(e);
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void removeItem(RemoveItemRequest request, StreamObserver<CartResponse> observer) {
        try {
            observer.onNext(CartResponse.newBuilder()
                    .setCart(toProto(cartService.remove(request.getUserId(), request.getProductId()))).build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void clearCart(ClearCartRequest request, StreamObserver<CartResponse> observer) {
        try {
            observer.onNext(CartResponse.newBuilder().setCart(toProto(cartService.clear(request.getUserId()))).build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void checkout(CheckoutRequest request, StreamObserver<CheckoutResponse> observer) {
        try {
            CartView view = cartService.checkout(request.getUserId());
            CheckoutResponse.Builder builder = CheckoutResponse.newBuilder()
                    .setCartId(view.cartId())
                    .setTotal(view.total().doubleValue())
                    .setStatus("PENDING");
            for (var item : view.items()) {
                builder.addItems(com.estudo.cart.grpc.CartProto.CartItem.newBuilder()
                        .setProductId(item.productId())
                        .setName(item.name())
                        .setQuantity(item.quantity())
                        .setUnitPrice(item.unitPrice().doubleValue())
                        .build());
            }
            observer.onNext(builder.build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private Cart toProto(CartView view) {
        Cart.Builder builder = Cart.newBuilder()
                .setCartId(view.cartId())
                .setUserId(view.userId())
                .setTotal(view.total().doubleValue());
        for (var item : view.items()) {
            builder.addItems(com.estudo.cart.grpc.CartProto.CartItem.newBuilder()
                    .setProductId(item.productId())
                    .setName(item.name())
                    .setQuantity(item.quantity())
                    .setUnitPrice(item.unitPrice().doubleValue())
                    .build());
        }
        return builder.build();
    }
}