package com.estudo.grpclab;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;

/**
 * Interceptor de CLIENTE: grava a metadata 'authorization' (token simulado)
 * em toda chamada gRPC. Demonstra a gravacao/propagacao (ADR-002/ADR-005).
 */
public class AuthClientInterceptor implements ClientInterceptor {

    private static final Metadata.Key<String> AUTH =
            Metadata.Key.of(LabMetadata.AUTH_HEADER, Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method,
            CallOptions callOptions,
            Channel next) {
        return new ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(
                next.newCall(method, callOptions)) {
            @Override
            public void start(ClientCall.Listener<RespT> responseListener, Metadata headers) {
                headers.put(AUTH, "token-abc123");
                super.start(responseListener, headers);
            }
        };
    }
}