package com.estudo.gateway.security;

/**
 * Token valido mas role insuficiente (Fase 4 / Task 03). O GrpcBridge
 * converte em 403 com corpo {"error": mensagem}.
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}