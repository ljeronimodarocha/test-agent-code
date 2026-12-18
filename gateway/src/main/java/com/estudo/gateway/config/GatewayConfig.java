package com.estudo.gateway.config;

import com.estudo.gateway.bridge.GrpcBridge;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

/**
 * Rotas do gateway (Fase 4 / Task 01): cada rota casa path + method e usa o
 * GrpcBridge como filter. O filter short-circuita o chain — a tradus
 * REST->gRPC acontece dentro do filter, sem proxy para um URI downstream
 * (por isso o URI da rota e apenas um placeholder "no-op").
 *
 * A superficie REST espelha o monolito (mesmos paths): /auth, /products,
 * /cart, /orders, /notifications. As politicas por rota (Task 03) ficam em
 * RoutePolicies e sao aplicadas pelo GrpcBridge: cart/orders/notifications
 * exigem auth; escritas de produto exigem role ADMIN; leituras publicas
 * seguem abertas.
 */
@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder, GrpcBridge bridge) {
        return builder.routes()
                // auth (publico: emite os tokens)
                .route("auth-register", r -> r.path("/auth/register").and().method(HttpMethod.POST)
                        .filters(spec -> spec.filter(bridge.bridge("auth-register"))).uri("no-op://gateway"))
                .route("auth-login", r -> r.path("/auth/login").and().method(HttpMethod.POST)
                        .filters(spec -> spec.filter(bridge.bridge("auth-login"))).uri("no-op://gateway"))
                .route("auth-refresh", r -> r.path("/auth/refresh").and().method(HttpMethod.POST)
                        .filters(spec -> spec.filter(bridge.bridge("auth-refresh"))).uri("no-op://gateway"))
                // catalog: leituras publicas; escritas exigem ADMIN (Task 03)
                .route("products-list", r -> r.path("/products").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("products-list"))).uri("no-op://gateway"))
                .route("products-create", r -> r.path("/products").and().method(HttpMethod.POST)
                        .filters(spec -> spec.filter(bridge.bridge("products-create"))).uri("no-op://gateway"))
                .route("products-get", r -> r.path("/products/**").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("products-get"))).uri("no-op://gateway"))
                .route("products-update", r -> r.path("/products/**").and().method(HttpMethod.PUT)
                        .filters(spec -> spec.filter(bridge.bridge("products-update"))).uri("no-op://gateway"))
                .route("products-delete", r -> r.path("/products/**").and().method(HttpMethod.DELETE)
                        .filters(spec -> spec.filter(bridge.bridge("products-delete"))).uri("no-op://gateway"))
                // cart (protegido: userId vem do token)
                .route("cart-get", r -> r.path("/cart").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("cart-get"))).uri("no-op://gateway"))
                .route("cart-clear", r -> r.path("/cart").and().method(HttpMethod.DELETE)
                        .filters(spec -> spec.filter(bridge.bridge("cart-clear"))).uri("no-op://gateway"))
                .route("cart-add", r -> r.path("/cart/items").and().method(HttpMethod.POST)
                        .filters(spec -> spec.filter(bridge.bridge("cart-add"))).uri("no-op://gateway"))
                .route("cart-remove", r -> r.path("/cart/items/**").and().method(HttpMethod.DELETE)
                        .filters(spec -> spec.filter(bridge.bridge("cart-remove"))).uri("no-op://gateway"))
                // orders (protegido; checkout ANTES do /** para nao colidir)
                .route("orders-checkout", r -> r.path("/orders/checkout").and().method(HttpMethod.POST)
                        .filters(spec -> spec.filter(bridge.bridge("orders-checkout"))).uri("no-op://gateway"))
                .route("orders-list", r -> r.path("/orders").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("orders-list"))).uri("no-op://gateway"))
                .route("orders-get", r -> r.path("/orders/**").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("orders-get"))).uri("no-op://gateway"))
                // notifications (protegido)
                .route("notifications-list", r -> r.path("/notifications").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("notifications-list"))).uri("no-op://gateway"))
                // admin (Fase 9 / task 01): exigem role ADMIN
                .route("admin-users", r -> r.path("/admin/users").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("admin-users"))).uri("no-op://gateway"))
                .route("admin-orders", r -> r.path("/admin/orders").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("admin-orders"))).uri("no-op://gateway"))
                .route("admin-payments", r -> r.path("/admin/payments").and().method(HttpMethod.GET)
                        .filters(spec -> spec.filter(bridge.bridge("admin-payments"))).uri("no-op://gateway"))
                .build();
    }
}