package com.estudo.monolith.service;

import com.estudo.cart.grpc.CartProto.AddItemRequest;
import com.estudo.cart.grpc.CartProto.Cart;
import com.estudo.cart.grpc.CartProto.ClearCartRequest;
import com.estudo.cart.grpc.CartProto.GetCartRequest;
import com.estudo.cart.grpc.CartProto.RemoveItemRequest;
import com.estudo.cart.grpc.CartServiceGrpc;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Carrinho do monolito apos a extracao (Fase 3 / Task 01): tudo delega ao
 * cart-service via gRPC (chamada sincrona com deadline). As tabelas carts/
 * cart_items sairam do schema do monolito.
 */
@Service
public class CartService {

    private static final long DEADLINE_SECONDS = 2;

    private final CartServiceGrpc.CartServiceBlockingStub cartStub;

    public CartService(CartServiceGrpc.CartServiceBlockingStub cartStub) {
        this.cartStub = cartStub;
    }

    public record ItemView(long productId, String name, int quantity, BigDecimal unitPrice) {
    }

    public record CartView(long cartId, long userId, List<ItemView> items, BigDecimal total) {
    }

    public CartView get(long userId) {
        return toView(cartStub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .getCart(GetCartRequest.newBuilder().setUserId(userId).build()).getCart());
    }

    public CartView add(long userId, long productId, int quantity) {
        return toView(cartStub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .addItem(AddItemRequest.newBuilder()
                        .setUserId(userId).setProductId(productId).setQuantity(quantity).build()).getCart());
    }

    public CartView remove(long userId, long productId) {
        return toView(cartStub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .removeItem(RemoveItemRequest.newBuilder()
                        .setUserId(userId).setProductId(productId).build()).getCart());
    }

    public CartView clear(long userId) {
        return toView(cartStub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .clearCart(ClearCartRequest.newBuilder().setUserId(userId).build()).getCart());
    }

    private CartView toView(Cart cart) {
        List<ItemView> items = cart.getItemsList().stream()
                .map(i -> new ItemView(i.getProductId(), i.getName(), i.getQuantity(),
                        BigDecimal.valueOf(i.getUnitPrice())))
                .toList();
        return new CartView(cart.getCartId(), cart.getUserId(), items, BigDecimal.valueOf(cart.getTotal()));
    }
}