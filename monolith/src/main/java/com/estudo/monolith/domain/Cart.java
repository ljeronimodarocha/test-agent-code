package com.estudo.monolith.domain;

import java.util.ArrayList;
import java.util.List;

/** Carrinho por usuario. */
public class Cart {

    private final long userId;
    private final List<CartItem> items = new ArrayList<>();

    public Cart(long userId) {
        this.userId = userId;
    }

    public long getUserId() {
        return userId;
    }

    public List<CartItem> getItems() {
        return items;
    }

    public void add(CartItem item) {
        items.removeIf(existing -> existing.productId() == item.productId());
        items.add(item);
    }

    public void remove(long productId) {
        items.removeIf(item -> item.productId() == productId);
    }

    public void clear() {
        items.clear();
    }
}