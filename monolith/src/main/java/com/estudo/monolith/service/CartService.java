package com.estudo.monolith.service;

import com.estudo.monolith.domain.Cart;
import com.estudo.monolith.domain.CartItem;
import com.estudo.monolith.domain.Product;
import com.estudo.monolith.repo.CartRepo;
import org.springframework.stereotype.Service;

/** Carrinho por usuario. */
@Service
public class CartService {

    private final CartRepo cartRepo;
    private final CatalogService catalogService;

    public CartService(CartRepo cartRepo, CatalogService catalogService) {
        this.cartRepo = cartRepo;
        this.catalogService = catalogService;
    }

    public Cart get(long userId) {
        return cartRepo.findOrCreate(userId);
    }

    public Cart add(long userId, long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva");
        }
        Product product = catalogService.get(productId);
        Cart cart = cartRepo.findOrCreate(userId);
        cart.add(new CartItem(product.id(), product.name(), quantity, product.price()));
        return cart;
    }

    public Cart remove(long userId, long productId) {
        Cart cart = cartRepo.findOrCreate(userId);
        cart.remove(productId);
        return cart;
    }

    public Cart clear(long userId) {
        Cart cart = cartRepo.findOrCreate(userId);
        cart.clear();
        return cart;
    }
}