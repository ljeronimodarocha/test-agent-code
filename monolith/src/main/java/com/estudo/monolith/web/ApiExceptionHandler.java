package com.estudo.monolith.web;

import com.estudo.monolith.service.GrpcServiceException;
import io.grpc.StatusRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Converte IllegalArgumentException em 400 e falhas gRPC preservando o codigo
 * de status (Fase 11 / task 05). Antes, todo erro gRPC era achatado: o
 * AuthService lancava IllegalArgumentException (tudo -> 400) e o
 * Order/CatalogService IllegalStateException (tudo -> 500), perdendo a diferenca
 * entre erro de transporte e erro de negocio. Agora o GrpcServiceException
 * preserva o StatusRuntimeException original e o mapeamento espelha o
 * GrpcBridge.statusOf do gateway: UNAVAILABLE/DEADLINE_EXCEEDED -> 503,
 * NOT_FOUND -> 404, INVALID_ARGUMENT -> 400, FAILED_PRECONDITION -> 422,
 * ALREADY_EXISTS -> 409, UNAUTHENTICATED -> 401.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badRequest(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler(GrpcServiceException.class)
    public ResponseEntity<Map<String, String>> grpcFailure(GrpcServiceException e) {
        return ResponseEntity.status(statusOf(e)).body(Map.of("error", e.getMessage()));
    }

    private HttpStatus statusOf(GrpcServiceException e) {
        if (e.getCause() instanceof StatusRuntimeException grpc) {
            return switch (grpc.getStatus().getCode()) {
                case NOT_FOUND -> HttpStatus.NOT_FOUND;
                case INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST;
                case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
                case ALREADY_EXISTS -> HttpStatus.CONFLICT;
                case FAILED_PRECONDITION -> HttpStatus.UNPROCESSABLE_ENTITY;
                case UNAVAILABLE, DEADLINE_EXCEEDED -> HttpStatus.SERVICE_UNAVAILABLE;
                default -> HttpStatus.INTERNAL_SERVER_ERROR;
            };
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
