package com.estudo.monolith.repo;

import com.estudo.monolith.domain.Cart;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Repositorio em memoria de carrinhos (um por usuario). */
@Repository
public class CartRepo {

    private final Map<Long, Cart> carts = new ConcurrentHashMap<>();

    public Cart findOrCreate(long userId) {
        return carts.computeIfAbsent(userId, Cart::new);
    }

    public Optional<Cart> find(long userId) {
        return Optional.ofNullable(carts.get(userId));
    }
}