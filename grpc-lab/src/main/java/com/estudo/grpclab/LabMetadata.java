package com.estudo.grpclab;

import io.grpc.Context;

/**
 * Chaves de metadata compartilhadas pelo lab gRPC (Fase 0 / Task 03).
 * Simula a propagacao de JWT (ADR-005) nos metadados gRPC.
 */
public final class LabMetadata {
    /** Header/metadata que carrega o "token" simulado. */
    public static final String AUTH_HEADER = "authorization";

    /** Context key para propagar o valor dentro do servidor. */
    public static final Context.Key<String> AUTH_CONTEXT_KEY = Context.key("authorization");

    private LabMetadata() {}
}