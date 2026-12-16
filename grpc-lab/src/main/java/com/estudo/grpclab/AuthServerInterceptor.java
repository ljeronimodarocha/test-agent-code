package com.estudo.grpclab;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;

/**
 * Interceptor de SERVER: le a metadata 'authorization' recebida, loga e
 *propaga o valor no Context para que o servico a leia. Demonstra a leitura.
 */
public class AuthServerInterceptor implements ServerInterceptor {

    private static final Metadata.Key<String> AUTH =
            Metadata.Key.of(LabMetadata.AUTH_HEADER, Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <RequestT, ResponseT> ServerCall.Listener<RequestT> interceptCall(
            ServerCall<RequestT, ResponseT> call,
            Metadata headers,
            ServerCallHandler<RequestT, ResponseT> next) {
        String auth = headers.get(AUTH);
        System.out.println("[server-interceptor] metadata 'authorization' recebida = " + auth);
        Context context = Context.current().withValue(LabMetadata.AUTH_CONTEXT_KEY, auth == null ? "" : auth);
        return Contexts.interceptCall(context, call, headers, next);
    }
}