package com.estudo.gateway.security;

import io.grpc.CallCredentials;
import io.grpc.Metadata;

import java.util.concurrent.Executor;

/**
 * Propagacao do Bearer token nos metadados gRPC (ADR-005 / Fase 4 Task 02):
 * o gateway anexa o header 'authorization' recebido (valor cru, ex.:
 * "Bearer eyJ...") a cada chamada interna. Sem token (rotas publicas), a
 * chamada segue com metadata vazia. O padrao espelha o jwt-lab da Fase 0.
 */
public final class BearerCredentials extends CallCredentials {

    /** Metadata 'authorization' — mesma chave do lab gRPC/JWT (Fase 0). */
    public static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private final String authorization;

    /** @param authorization valor cru do header Authorization, ou null. */
    public BearerCredentials(String authorization) {
        this.authorization = authorization;
    }

    @Override
    public void applyRequestMetadata(RequestInfo requestInfo, Executor appExecutor,
                                     MetadataApplier applier) {
        Metadata headers = new Metadata();
        if (authorization != null && !authorization.isBlank()) {
            headers.put(AUTHORIZATION, authorization);
        }
        applier.apply(headers);
    }

    @Override
    public void thisUsesUnstableApi() {
        // API estavel em grpc-java 1.63.
    }
}