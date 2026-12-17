package com.estudo.auth.grpc;

import com.estudo.auth.grpc.AuthProto.GetMeRequest;
import com.estudo.auth.grpc.AuthProto.GetMeResponse;
import com.estudo.auth.grpc.AuthProto.ListUsersRequest;
import com.estudo.auth.grpc.AuthProto.ListUsersResponse;
import com.estudo.auth.grpc.AuthProto.LoginRequest;
import com.estudo.auth.grpc.AuthProto.LoginResponse;
import com.estudo.auth.grpc.AuthProto.RefreshRequest;
import com.estudo.auth.grpc.AuthProto.RefreshResponse;
import com.estudo.auth.grpc.AuthProto.RegisterRequest;
import com.estudo.auth.grpc.AuthProto.RegisterResponse;
import com.estudo.auth.grpc.AuthProto.UserRecord;
import com.estudo.auth.grpc.AuthServiceGrpc;
import com.estudo.auth.service.AuthService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

/** Endpoint gRPC do auth-service (Register/Login/Refresh/GetMe/ListUsers). */
@GrpcService
public class AuthGrpcService extends AuthServiceGrpc.AuthServiceImplBase {

    private final AuthService authService;

    public AuthGrpcService(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void register(RegisterRequest request, StreamObserver<RegisterResponse> observer) {
        try {
            var result = authService.register(request.getEmail(), request.getPassword(), request.getRole());
            observer.onNext(RegisterResponse.newBuilder()
                    .setUserId(result.userId())
                    .setEmail(result.email())
                    .setRole(result.role())
                    .setAccessToken(result.tokens().accessToken())
                    .setRefreshToken(result.tokens().refreshToken())
                    .build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void login(LoginRequest request, StreamObserver<LoginResponse> observer) {
        try {
            var result = authService.login(request.getEmail(), request.getPassword());
            observer.onNext(LoginResponse.newBuilder()
                    .setUserId(result.userId())
                    .setEmail(result.email())
                    .setRole(result.role())
                    .setAccessToken(result.tokens().accessToken())
                    .setRefreshToken(result.tokens().refreshToken())
                    .build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.UNAUTHENTICATED.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void refresh(RefreshRequest request, StreamObserver<RefreshResponse> observer) {
        try {
            var tokens = authService.refresh(request.getRefreshToken());
            observer.onNext(RefreshResponse.newBuilder()
                    .setAccessToken(tokens.accessToken())
                    .setRefreshToken(tokens.refreshToken())
                    .build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.UNAUTHENTICATED.withDescription("refresh invalido: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getMe(GetMeRequest request, StreamObserver<GetMeResponse> observer) {
        try {
            var me = authService.getMe(request.getAccessToken());
            observer.onNext(GetMeResponse.newBuilder()
                    .setUserId(me.userId())
                    .setEmail(me.email())
                    .setRole(me.role())
                    .build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.UNAUTHENTICATED.withDescription("token invalido: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void listUsers(ListUsersRequest request, StreamObserver<ListUsersResponse> observer) {
        try {
            ListUsersResponse.Builder builder = ListUsersResponse.newBuilder();
            for (var user : authService.listUsers()) {
                builder.addUsers(UserRecord.newBuilder()
                        .setId(user.id())
                        .setEmail(user.email())
                        .setRole(user.role())
                        .build());
            }
            observer.onNext(builder.build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }
}