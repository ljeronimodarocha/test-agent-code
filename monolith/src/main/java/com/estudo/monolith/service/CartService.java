package com.estudo.monolith.service;

import com.estudo.monolith.domain.Cart;
import com.estudo.monolith.domain.CartItem;
import com.estudo.monolith.repo.CartItemRepository;
import com.estudo.monolith.repo.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Carrinho por usuario. Persistencia: carts + cart_items. */
@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CatalogService catalogService;

    public CartService(CartRepository cartRepository, CartItemRepository cartItemRepository,
                       CatalogService catalogService) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.catalogService = catalogService;
    }

    public Cart get(long userId) {
        Cart cart = findOrCreate(userId);
        cart.setItems(cartItemRepository.findByCartId(cart.getId()));
        return cart;
    }

    @Transactional
    public Cart add(long userId, long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva");
        }
        var product = catalogService.get(productId);
        Cart cart = findOrCreate(userId);
        // substitui item existente do mesmo produto (semantica do monolito)
        cartItemRepository.deleteByCartIdAndProductId(cart.getId(), productId);
        cartItemRepository.save(new CartItem(cart.getId(), product.getId(), product.getName(),
                quantity, product.getPrice()));
        return get(userId);
    }

    @Transactional
    public Cart remove(long userId, long productId) {
        Cart cart = findOrCreate(userId);
        cartItemRepository.deleteByCartIdAndProductId(cart.getId(), productId);
        return get(userId);
    }

    @Transactional
    public Cart clear(long userId) {
        Cart cart = findOrCreate(userId);
        cartItemRepository.deleteByCartId(cart.getId());
        return get(userId);
    }

    @Transactional
    Cart findOrCreate(long userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> cartRepository.save(new Cart(userId)));
    }
}