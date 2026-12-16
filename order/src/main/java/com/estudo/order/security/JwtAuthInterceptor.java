package com.estudo.order.security;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Interceptor de SERVER (ADR-005 / Fase 4 Task 02): le o metadata
 * 'authorization' propagado pela borda e valida o JWT (assinatura +
 * expiracao). Order exige auth (exigencia na borda, nos adapters). alem
 * disso, o valor validado entra no Context para que a saga (order ->
 * catalog/payment) propague o token nas chamadas internas — mesmo padrao
 * do lab gRPC da Fase 0.
 */
public class JwtAuthInterceptor implements ServerInterceptor {

    public static final String AUTH_HEADER = "authorization";
    public static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of(AUTH_HEADER, Metadata.ASCII_STRING_MARSHALLER);

    /** Context key para propagar o token dentro do servico (saga). */
    public static final Context.Key<String> AUTH_CONTEXT_KEY = Context.key("authorization");

    private final SecretKey key;

    public JwtAuthInterceptor(String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        String authorization = headers.get(AUTHORIZATION);
        if (authorization == null || authorization.isBlank()) {
            return next.startCall(call, headers);
        }
        String token = authorization.startsWith("Bearer ")
                ? authorization.substring("Bearer ".length())
                : authorization;
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
        } catch (JwtException e) {
            call.close(Status.UNAUTHENTICATED.withDescription("token invalido ou expirado"),
                    new Metadata());
            return new ServerCall.Listener<ReqT>() {
            };
        }
        System.out.println("[grpc-auth] metadata 'authorization' validada: "
                + call.getMethodDescriptor().getFullMethodName());
        Context context = Context.current().withValue(AUTH_CONTEXT_KEY, authorization);
        return Contexts.interceptCall(context, call, headers, next);
    }
}