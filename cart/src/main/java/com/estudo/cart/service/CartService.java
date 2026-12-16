package com.estudo.cart.service;

import com.estudo.cart.domain.Cart;
import com.estudo.cart.domain.CartItem;
import com.estudo.cart.repo.CartItemRepository;
import com.estudo.cart.repo.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Regras do cart-service: carrinho por user_id com snapshot de produto.
 * O snapshot (nome/preço) vem do catalog-service via gRPC (chamada feita no
 * endpoint gRPC; aqui so persistencia).
 */
@Service
public class CartService {

    public record ItemView(long productId, String name, int quantity, BigDecimal unitPrice) {
    }

    public record CartView(long cartId, long userId, List<ItemView> items, BigDecimal total) {
    }

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;

    public CartService(CartRepository cartRepository, CartItemRepository cartItemRepository) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
    }

    public CartView get(long userId) {
        Cart cart = findOrCreate(userId);
        return toView(cart);
    }

    @Transactional
    public CartView add(long userId, long productId, String name, BigDecimal unitPrice, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva");
        }
        Cart cart = findOrCreate(userId);
        // substitui item existente do mesmo produto (semantica do estudio)
        cartItemRepository.deleteByCartIdAndProductId(cart.getId(), productId);
        cartItemRepository.save(new CartItem(cart.getId(), productId, name, quantity, unitPrice));
        touch(cart);
        return toView(cart);
    }

    @Transactional
    public CartView remove(long userId, long productId) {
        Cart cart = findOrCreate(userId);
        cartItemRepository.deleteByCartIdAndProductId(cart.getId(), productId);
        touch(cart);
        return toView(cart);
    }

    @Transactional
    public CartView clear(long userId) {
        Cart cart = findOrCreate(userId);
        cartItemRepository.deleteByCartId(cart.getId());
        touch(cart);
        return toView(cart);
    }

    @Transactional
    public CartView checkout(long userId) {
        Cart cart = findOrCreate(userId);
        CartView view = toView(cart);
        if (view.items().isEmpty()) {
            throw new IllegalArgumentException("carrinho vazio: nada para fazer checkout");
        }
        // Stub ate a task 02 (order-service) e a saga da task 04: o carrinho
        // permanece e o checkout sera orquestrado pelo order-service.
        return view;
    }

    /** Cleanup de carrinhos abandonados (extra didatico): remove carts inativos ha mais do que o TTL. */
    @Transactional
    public int cleanupAbandoned(int ttlMinutes) {
        Instant cutoff = Instant.now().minusSeconds(ttlMinutes * 60L);
        List<Cart> abandoned = cartRepository.findByUpdatedAtBefore(cutoff);
        abandoned.forEach(cart -> cartItemRepository.deleteByCartId(cart.getId()));
        cartRepository.deleteAll(abandoned);
        return abandoned.size();
    }

    private Cart findOrCreate(long userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> cartRepository.save(new Cart(userId)));
    }

    private void touch(Cart cart) {
        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);
    }

    private CartView toView(Cart cart) {
        List<CartItem> items = cartItemRepository.findByCartId(cart.getId());
        List<ItemView> views = items.stream()
                .map(i -> new ItemView(i.getProductId(), i.getName(), i.getQuantity(), i.getUnitPrice()))
                .toList();
        BigDecimal total = items.stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartView(cart.getId(), cart.getUserId(), views, total);
    }
}