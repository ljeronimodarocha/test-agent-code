package com.estudo.monolith.web;

import com.estudo.monolith.domain.Cart;
import com.estudo.monolith.service.CartService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Carrinho do usuario autenticado (userId vem do token via AuthFilter). */
@RestController
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    public record CartItemRequest(long productId, int quantity) {
    }

    @GetMapping
    public Cart get(HttpServletRequest request) {
        return cartService.get(userId(request));
    }

    @PostMapping("/items")
    public Cart add(HttpServletRequest request, @RequestBody CartItemRequest body) {
        return cartService.add(userId(request), body.productId(), body.quantity());
    }

    @DeleteMapping("/items/{productId}")
    public Cart remove(HttpServletRequest request, @PathVariable long productId) {
        return cartService.remove(userId(request), productId);
    }

    @DeleteMapping
    public Cart clear(HttpServletRequest request) {
        return cartService.clear(userId(request));
    }

    private long userId(HttpServletRequest request) {
        return (long) request.getAttribute("userId");
    }
}