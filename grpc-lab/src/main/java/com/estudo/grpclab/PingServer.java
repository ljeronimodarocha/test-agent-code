package com.estudo.grpclab;

import com.estudo.grpclab.grpc.PingProto;
import com.estudo.grpclab.grpc.PingServiceGrpc;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerInterceptors;
import io.grpc.stub.StreamObserver;

/**
 * Server gRPC de exemplo (Fase 0 / Task 03).
 * - Ping: responde rapido e ecoa a metadata 'authorization' recebida.
 * - SlowPing: dorme ~2s, para demonstrar deadline (DEADLINE_EXCEEDED).
 */
public class PingServer {

    public static void main(String[] args) throws Exception {
        int port = 9090;

        PingServiceGrpc.PingServiceImplBase service = new PingServiceGrpc.PingServiceImplBase() {
            @Override
            public void ping(PingProto.PingRequest request, StreamObserver<PingProto.PingResponse> observer) {
                String auth = LabMetadata.AUTH_CONTEXT_KEY.get();
                observer.onNext(PingProto.PingResponse.newBuilder()
                        .setPong("pong:" + request.getMessage())
                        .setEchoedMetadata(auth == null ? "" : auth)
                        .build());
                observer.onCompleted();
            }

            @Override
            public void slowPing(PingProto.PingRequest request, StreamObserver<PingProto.PingResponse> observer) {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                observer.onNext(PingProto.PingResponse.newBuilder()
                        .setPong("slow-pong:" + request.getMessage())
                        .build());
                observer.onCompleted();
            }
        };

        Server server = ServerBuilder.forPort(port)
                .addService(ServerInterceptors.intercept(service, new AuthServerInterceptor()))
                .build();
        server.start();
        System.out.println("[server] PingServer ouvindo na porta " + port);
        server.awaitTermination();
    }
}