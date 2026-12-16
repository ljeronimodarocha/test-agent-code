package com.estudo.gateway.security;

/**
 * Politicas de acesso por rota (Fase 4 / Task 03, ADR-005):
 * - PUBLIC: aberta (sem token); token invalido ainda eh rejeitado (401).
 * - AUTHENTICATED: exige JWT valido (sem token -> 401). Cart/order/notifications.
 * - ADMIN: exige JWT valido + role ADMIN no token (role insuficiente -> 403).
 */
public enum RoutePolicy {
    PUBLIC,
    AUTHENTICATED,
    ADMIN
}