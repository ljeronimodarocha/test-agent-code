package com.estudo.monolith.web;

import com.estudo.monolith.service.GrpcServiceException;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste unitario do mapeamento de erro gRPC -> HTTP (Fase 11 / task 05).
 * Cobre: erro de transporte (UNAVAILABLE/DEADLINE_EXCEEDED) -> 503 (nao 400),
 * erro de negocio preservado (NOT_FOUND -> 404, INVALID_ARGUMENT -> 400,
 * FAILED_PRECONDITION -> 422, ALREADY_EXISTS -> 409) e IllegalArgumentException
 * -> 400 (comportamento anterior preservado). Espelha o GrpcBridge.statusOf do
 * gateway. JUnit puro, sem contexto Spring nem banco.
 */
class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    private GrpcServiceException grpcFailure(Status.Code code) {
        return new GrpcServiceException("servico falhou",
                Status.fromCode(code).withDescription("simulado").asRuntimeException());
    }

    @Test
    void unavailableVira503() {
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(grpcFailure(Status.Code.UNAVAILABLE));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertTrue(response.getBody().get("error").contains("servico falhou"));
    }

    @Test
    void deadlineExceededVira503() {
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(grpcFailure(Status.Code.DEADLINE_EXCEEDED));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void notFoundVira404() {
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(grpcFailure(Status.Code.NOT_FOUND));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void invalidArgumentVira400() {
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(grpcFailure(Status.Code.INVALID_ARGUMENT));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void failedPreconditionVira422() {
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(grpcFailure(Status.Code.FAILED_PRECONDITION));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, response.getStatusCode());
    }

    @Test
    void alreadyExistsVira409() {
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(grpcFailure(Status.Code.ALREADY_EXISTS));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void semCausaGrpcVira500() {
        GrpcServiceException semCausa = new GrpcServiceException("falhou", null);
        ResponseEntity<Map<String, String>> response = handler.grpcFailure(semCausa);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
    }

    @Test
    void illegalArgumentContinua400() {
        Map<String, String> body = handler.badRequest(new IllegalArgumentException("campo obrigatorio"));
        assertEquals("campo obrigatorio", body.get("error"));
    }
}