package com.estudo.gateway.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste unitario da autorizacao por rota do gateway (Fase 11 / task 10).
 * Cobre o fail-closed (rota desconhecida -> AUTHENTICATED) e a politicas explicitas:
 * PUBLIC (auth/catalog-leitura), ADMIN (escritas de produto + admin), AUTHENTICATED
 * (cart/orders/notifications). Sem contexto Spring.
 */
class RoutePoliciesTest {

    private final RoutePolicies policies = new RoutePolicies();

    @Test
    void rotaDesconhecidaCaiEmAuthenticatedFailClosed() {
        assertThat(policies.of("rota-que-nao-existe")).isEqualTo(RoutePolicy.AUTHENTICATED);
    }

    @Test
    void rotaNullCaiEmAuthenticatedFailClosed() {
        assertThat(policies.of(null)).isEqualTo(RoutePolicy.AUTHENTICATED);
    }

    @Test
    void rotasDeAuthSaoPublicas() {
        assertThat(policies.of("auth-register")).isEqualTo(RoutePolicy.PUBLIC);
        assertThat(policies.of("auth-login")).isEqualTo(RoutePolicy.PUBLIC);
        assertThat(policies.of("auth-refresh")).isEqualTo(RoutePolicy.PUBLIC);
    }

    @Test
    void leiturasDeProductoSaoPublicasEEscritasExigemAdmin() {
        assertThat(policies.of("products-list")).isEqualTo(RoutePolicy.PUBLIC);
        assertThat(policies.of("products-get")).isEqualTo(RoutePolicy.PUBLIC);
        assertThat(policies.of("products-create")).isEqualTo(RoutePolicy.ADMIN);
        assertThat(policies.of("products-update")).isEqualTo(RoutePolicy.ADMIN);
        assertThat(policies.of("products-delete")).isEqualTo(RoutePolicy.ADMIN);
    }

    @Test
    void cartOrdersNotificationsExigemAutenticado() {
        assertThat(policies.of("cart-get")).isEqualTo(RoutePolicy.AUTHENTICATED);
        assertThat(policies.of("cart-add")).isEqualTo(RoutePolicy.AUTHENTICATED);
        assertThat(policies.of("orders-checkout")).isEqualTo(RoutePolicy.AUTHENTICATED);
        assertThat(policies.of("orders-list")).isEqualTo(RoutePolicy.AUTHENTICATED);
        assertThat(policies.of("notifications-list")).isEqualTo(RoutePolicy.AUTHENTICATED);
    }

    @Test
    void rotasAdminExigemAdmin() {
        assertThat(policies.of("admin-users")).isEqualTo(RoutePolicy.ADMIN);
        assertThat(policies.of("admin-orders")).isEqualTo(RoutePolicy.ADMIN);
        assertThat(policies.of("admin-payments")).isEqualTo(RoutePolicy.ADMIN);
    }
}