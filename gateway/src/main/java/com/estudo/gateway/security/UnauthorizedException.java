package com.estudo.gateway.security;

/**
 * Token ausente/invalido nas rotas protegidas. O GrpcBridge converte em
 * 401 com corpo {"error": mensagem}.
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}