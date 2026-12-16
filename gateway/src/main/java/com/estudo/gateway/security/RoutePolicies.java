package com.estudo.gateway.security;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Registro de politicas por rota (Fase 4 / Task 03). Cada routeName do
 * GatewayConfig tem uma politica explicita: cart/orders/notifications exigem
 * auth; escritas de produto (catalog) exigem role ADMIN; leituras publicas e
 * auth (login/register) ficam abertas.
 */
@Component
public class RoutePolicies {

    private static final Map<String, RoutePolicy> POLICIES = Map.ofEntries(
            // auth: publico (emite os tokens)
            Map.entry("auth-register", RoutePolicy.PUBLIC),
            Map.entry("auth-login", RoutePolicy.PUBLIC),
            // catalog: leituras publicas; escritas exigem ADMIN
            Map.entry("products-list", RoutePolicy.PUBLIC),
            Map.entry("products-get", RoutePolicy.PUBLIC),
            Map.entry("products-create", RoutePolicy.ADMIN),
            Map.entry("products-update", RoutePolicy.ADMIN),
            Map.entry("products-delete", RoutePolicy.ADMIN),
            // cart: exige auth
            Map.entry("cart-get", RoutePolicy.AUTHENTICATED),
            Map.entry("cart-add", RoutePolicy.AUTHENTICATED),
            Map.entry("cart-remove", RoutePolicy.AUTHENTICATED),
            Map.entry("cart-clear", RoutePolicy.AUTHENTICATED),
            // orders: exige auth
            Map.entry("orders-checkout", RoutePolicy.AUTHENTICATED),
            Map.entry("orders-list", RoutePolicy.AUTHENTICATED),
            Map.entry("orders-get", RoutePolicy.AUTHENTICATED),
            // notifications: exige auth
            Map.entry("notifications-list", RoutePolicy.AUTHENTICATED));

    /** Politica de uma rota; rota desconhecida cai em AUTHENTICATED (fail-closed). */
    public RoutePolicy of(String routeName) {
        RoutePolicy policy = POLICIES.get(routeName);
        if (policy == null) {
            return RoutePolicy.AUTHENTICATED;
        }
        return policy;
    }
}