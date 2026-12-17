package com.estudo.gateway.adapter;

import com.estudo.auth.grpc.AuthProto.LoginRequest;
import com.estudo.auth.grpc.AuthProto.RefreshRequest;
import com.estudo.auth.grpc.AuthProto.RegisterRequest;
import com.estudo.auth.grpc.AuthServiceGrpc;
import com.estudo.gateway.config.GrpcClientConfig;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.support.RestSupport;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Tradus REST->gRPC do auth-service (Fase 4 / Task 01): /auth/register e
 * /auth/login viram chamadas gRPC Register/Login (deadline 2s); a resposta
 * com os tokens volta como JSON, espelhando o AuthController do monolito.
 * Register e Login devolvem mensagens distintas, mas com os mesmos campos;
 * o corpo JSON e montado a partir dos valores extraidos.
 */
@Component
public class AuthAdapter extends AbstractRestAdapter {

    private final AuthServiceGrpc.AuthServiceBlockingStub authStub;

    public AuthAdapter(RestSupport support, TokenService tokenService,
                       AuthServiceGrpc.AuthServiceBlockingStub authStub) {
        super(support, tokenService);
        this.authStub = authStub;
    }

    @Override
    public Map<String, Function<ServerWebExchange, Mono<Void>>> handlers() {
        return Map.of(
                "auth-register", this::register,
                "auth-login", this::login,
                "auth-refresh", this::refresh,
                "admin-users", this::listUsers);
    }

    private Mono<Void> register(ServerWebExchange exchange) {
        return support.jsonBody(exchange).flatMap(body -> {
            String email = requiredText(body, "email");
            String password = requiredText(body, "password");
            return grpcCall(() -> propagate(authStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                    .register(RegisterRequest.newBuilder()
                            .setEmail(email).setPassword(password).build()))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                            authResult(response.getUserId(), response.getEmail(),
                                    response.getRole(), response.getAccessToken(),
                                    response.getRefreshToken())));
        });
    }

    private Mono<Void> login(ServerWebExchange exchange) {
        return support.jsonBody(exchange).flatMap(body -> {
            String email = requiredText(body, "email");
            String password = requiredText(body, "password");
            return grpcCall(() -> propagate(authStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                    .login(LoginRequest.newBuilder()
                            .setEmail(email).setPassword(password).build()))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                            authResult(response.getUserId(), response.getEmail(),
                                    response.getRole(), response.getAccessToken(),
                                    response.getRefreshToken())));
        });
    }

    /** POST /auth/refresh (Fase 9 / task 01): refresh_token do corpo -> novos tokens. */
    private Mono<Void> refresh(ServerWebExchange exchange) {
        return support.jsonBody(exchange).flatMap(body -> {
            String refreshToken = requiredText(body, "refresh_token");
            return grpcCall(() -> propagate(authStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                    .refresh(RefreshRequest.newBuilder().setRefreshToken(refreshToken).build()))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                            tokens(response.getAccessToken(), response.getRefreshToken())));
        });
    }

    /** GET /admin/users (Fase 9 / task 01): ListUsers -> usuarios (id, email, role). */
    private Mono<Void> listUsers(ServerWebExchange exchange) {
        return grpcCall(() -> propagate(authStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .listUsers(com.estudo.auth.grpc.AuthProto.ListUsersRequest.newBuilder().build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        response.getUsersList().stream().map(u -> {
                            Map<String, Object> view = new LinkedHashMap<>();
                            view.put("id", u.getId());
                            view.put("email", u.getEmail());
                            view.put("role", u.getRole());
                            return view;
                        }).toList()));
    }

    private Map<String, Object> tokens(String accessToken, String refreshToken) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("accessToken", accessToken);
        map.put("refreshToken", refreshToken);
        return map;
    }

    private Map<String, Object> authResult(long userId, String email, String role,
                                           String accessToken, String refreshToken) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", userId);
        map.put("email", email);
        map.put("role", role);
        map.put("accessToken", accessToken);
        map.put("refreshToken", refreshToken);
        return map;
    }
}