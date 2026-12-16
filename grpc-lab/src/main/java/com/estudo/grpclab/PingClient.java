package com.estudo.grpclab;

import com.estudo.grpclab.grpc.PingProto;
import com.estudo.grpclab.grpc.PingServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import java.util.concurrent.TimeUnit;

/**
 * Client gRPC de exemplo (Fase 0 / Task 03).
 * - Chamada 1 (ping): deadline 1s -> sucesso; mostra a metadata ecoada.
 * - Chamada 2 (slowPing): deadline 0.5s contra server que dorme 2s -> DEADLINE_EXCEEDED.
 */
public class PingClient {

    public static void main(String[] args) {
        ManagedChannel channel = ManagedChannelBuilder.forAddress("localhost", 9090)
                .usePlaintext()
                .intercept(new AuthClientInterceptor())
                .build();

        PingServiceGrpc.PingServiceBlockingStub stub =
                PingServiceGrpc.newBlockingStub(channel)
                        .withDeadlineAfter(1, TimeUnit.SECONDS);

        // Chamada 1: ping com deadline 1s (server responde rapido) -> sucesso + metadata ecoada
        PingProto.PingResponse r1 = stub.ping(PingProto.PingRequest.newBuilder().setMessage("hello").build());
        System.out.println("[client] ping -> pong=" + r1.getPong() + " | echoed_metadata=" + r1.getEchoedMetadata());

        // Chamada 2: slowPing com deadline 0.5s (server dorme 2s) -> DEADLINE_EXCEEDED
        try {
            PingProto.PingResponse r2 = stub.withDeadlineAfter(500, TimeUnit.MILLISECONDS)
                    .slowPing(PingProto.PingRequest.newBuilder().setMessage("slow").build());
            System.out.println("[client] slowPing -> pong=" + r2.getPong());
        } catch (StatusRuntimeException e) {
            System.out.println("[client] slowPing falhou: status=" + e.getStatus().getCode()
                    + " (esperado DEADLINE_EXCEEDED)");
        }

        channel.shutdown();
    }
}