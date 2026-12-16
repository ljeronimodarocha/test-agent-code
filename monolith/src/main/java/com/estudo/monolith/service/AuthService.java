package com.estudo.monolith.service;

import com.estudo.auth.grpc.AuthProto.LoginRequest;
import com.estudo.auth.grpc.AuthProto.RegisterRequest;
import com.estudo.auth.grpc.AuthServiceGrpc;
import io.grpc.StatusRuntimeException;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Auth do monolito apos a extracao (Fase 2 / Task 01): registro/login delegados
 * ao auth-service via gRPC (chamada sincrona com deadline). O monolito nao acessa
 * mais o banco de auth (tabela users removida do schema).
 */
@Service
public class AuthService {

    private static final long DEADLINE_SECONDS = 2;

    private final AuthServiceGrpc.AuthServiceBlockingStub authStub;

    public AuthService(AuthServiceGrpc.AuthServiceBlockingStub authStub) {
        this.authStub = authStub;
    }

    public record AuthResult(long userId, String email, String role,
                             String accessToken, String refreshToken) {
    }

    public AuthResult register(String email, String password) {
        try {
            var response = authStub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                    .register(RegisterRequest.newBuilder()
                            .setEmail(email)
                            .setPassword(password)
                            .build());
            return toResult(response.getUserId(), response.getEmail(), response.getRole(),
                    response.getAccessToken(), response.getRefreshToken());
        } catch (StatusRuntimeException e) {
            throw new IllegalArgumentException(
                    "auth-service register falhou: " + e.getStatus().getDescription());
        }
    }

    public AuthResult login(String email, String password) {
        try {
            var response = authStub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                    .login(LoginRequest.newBuilder()
                            .setEmail(email)
                            .setPassword(password)
                            .build());
            return toResult(response.getUserId(), response.getEmail(), response.getRole(),
                    response.getAccessToken(), response.getRefreshToken());
        } catch (StatusRuntimeException e) {
            throw new IllegalArgumentException(
                    "auth-service login falhou: " + e.getStatus().getDescription());
        }
    }

    private AuthResult toResult(long userId, String email, String role,
                                String accessToken, String refreshToken) {
        return new AuthResult(userId, email, role, accessToken, refreshToken);
    }
}