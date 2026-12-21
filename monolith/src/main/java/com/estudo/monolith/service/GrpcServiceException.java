package com.estudo.monolith.service;

import io.grpc.StatusRuntimeException;

/**
 * Falha em chamada gRPC a um servico extraido (Fase 11 / task 05). Preserva o
 * StatusRuntimeException ORIGINAL como causa, para que o handler HTTP
 * (ApiExceptionHandler) mapeie o codigo de status corretamente —
 * UNAVAILABLE/DEADLINE_EXCEEDED -> 503 (erro de transporte), nao 400
 * "Bad Request". Antes, os servicos achatavam tudo em IllegalArgumentException
 * (400) ou IllegalStateException (500), perdendo o codigo do transporte.
 */
public class GrpcServiceException extends RuntimeException {

    public GrpcServiceException(String message, StatusRuntimeException cause) {
        super(message, cause);
    }
}
