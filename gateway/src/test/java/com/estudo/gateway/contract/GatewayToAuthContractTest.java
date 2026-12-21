package com.estudo.gateway.contract;

import com.estudo.auth.grpc.AuthProto.LoginRequest;
import com.estudo.auth.grpc.AuthProto.LoginResponse;
import com.estudo.auth.grpc.AuthProto.RefreshRequest;
import com.estudo.auth.grpc.AuthProto.RefreshResponse;
import com.estudo.auth.grpc.AuthProto.RegisterRequest;
import com.estudo.auth.grpc.AuthProto.RegisterResponse;
import com.estudo.auth.grpc.AuthProto.ListUsersRequest;
import com.estudo.auth.grpc.AuthProto.ListUsersResponse;
import com.estudo.auth.grpc.AuthProto.UserRecord;
import com.estudo.auth.grpc.AuthServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static com.estudo.gateway.contract.ContractSupport.assertField;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Teste de contrato gateway -> auth (Fase 11 / task 11).
 *
 * Servidor gRPC fake em localhost + client stub do gateway + validacao do
 * descritor do auth.proto (copia do gateway). Cobre os RPCs consumidos pelos
 * adapters: Register, Login, Refresh e ListUsers (area admin). Mudar o
 * auth.proto quebra estes testes.
 */
class GatewayToAuthContractTest {

    private Server server;
    private ManagedChannel channel;
    private AuthServiceGrpc.AuthServiceBlockingStub stub;
    private FakeAuthServer fake;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeAuthServer();
        server = ServerBuilder.forPort(0).addService(fake).build();
        server.start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort())
                .usePlaintext().build();
        stub = AuthServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        if (channel != null) {
            channel.shutdown();
        }
        if (server != null) {
            server.shutdown();
        }
    }

    @Test
    void registerRespeitaContrato() {
        RegisterResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .register(RegisterRequest.newBuilder()
                        .setEmail("ana@estudo.dev").setPassword("senha123").setRole("USER").build());

        assertEquals(1L, response.getUserId());
        assertEquals("ana@estudo.dev", response.getEmail());
        assertEquals("USER", response.getRole());
        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals("ana@estudo.dev", fake.lastRegister.getEmail());
    }

    @Test
    void loginRespeitaContrato() {
        LoginResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .login(LoginRequest.newBuilder()
                        .setEmail("ana@estudo.dev").setPassword("senha123").build());

        assertEquals(1L, response.getUserId());
        assertEquals("ana@estudo.dev", response.getEmail());
        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals("ana@estudo.dev", fake.lastLogin.getEmail());
    }

    @Test
    void refreshRespeitaContrato() {
        RefreshResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .refresh(RefreshRequest.newBuilder().setRefreshToken("token-de-refresh").build());

        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals("token-de-refresh", fake.lastRefresh.getRefreshToken());
    }

    @Test
    void listUsersRespeitaContrato() {
        ListUsersResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listUsers(ListUsersRequest.newBuilder().build());

        assertEquals(1, response.getUsersList().size());
        UserRecord user = response.getUsersList().get(0);
        assertEquals(1L, user.getId());
        assertEquals("ana@estudo.dev", user.getEmail());
    }

    @Test
    void protoAuthTemContratoEstavel() {
        assertField(RegisterRequest.getDescriptor(), "email", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RegisterRequest.getDescriptor(), "password", 2,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RegisterRequest.getDescriptor(), "role", 3,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);

        assertField(RegisterResponse.getDescriptor(), "user_id", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.INT64);
        assertField(RegisterResponse.getDescriptor(), "email", 2,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RegisterResponse.getDescriptor(), "role", 3,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RegisterResponse.getDescriptor(), "access_token", 4,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RegisterResponse.getDescriptor(), "refresh_token", 5,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);

        assertField(LoginRequest.getDescriptor(), "email", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(LoginRequest.getDescriptor(), "password", 2,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);

        assertField(RefreshRequest.getDescriptor(), "refresh_token", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RefreshResponse.getDescriptor(), "access_token", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(RefreshResponse.getDescriptor(), "refresh_token", 2,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);

        assertField(UserRecord.getDescriptor(), "id", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.INT64);
        assertField(UserRecord.getDescriptor(), "email", 2,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(UserRecord.getDescriptor(), "role", 3,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.STRING);
        assertField(ListUsersResponse.getDescriptor(), "users", 1,
                com.google.protobuf.Descriptors.FieldDescriptor.Type.MESSAGE);
    }

    /** Stub do auth-service que registra a ultima requisicao de cada RPC. */
    static class FakeAuthServer extends AuthServiceGrpc.AuthServiceImplBase {
        RegisterRequest lastRegister;
        LoginRequest lastLogin;
        RefreshRequest lastRefresh;

        @Override
        public void register(RegisterRequest request, StreamObserver<RegisterResponse> observer) {
            lastRegister = request;
            observer.onNext(RegisterResponse.newBuilder()
                    .setUserId(1).setEmail(request.getEmail()).setRole("USER")
                    .setAccessToken("access-token").setRefreshToken("refresh-token")
                    .build());
            observer.onCompleted();
        }

        @Override
        public void login(LoginRequest request, StreamObserver<LoginResponse> observer) {
            lastLogin = request;
            observer.onNext(LoginResponse.newBuilder()
                    .setUserId(1).setEmail(request.getEmail()).setRole("USER")
                    .setAccessToken("access-token").setRefreshToken("refresh-token")
                    .build());
            observer.onCompleted();
        }

        @Override
        public void refresh(RefreshRequest request, StreamObserver<RefreshResponse> observer) {
            lastRefresh = request;
            observer.onNext(RefreshResponse.newBuilder()
                    .setAccessToken("novo-access").setRefreshToken("novo-refresh")
                    .build());
            observer.onCompleted();
        }

        @Override
        public void listUsers(ListUsersRequest request, StreamObserver<ListUsersResponse> observer) {
            observer.onNext(ListUsersResponse.newBuilder()
                    .addUsers(UserRecord.newBuilder().setId(1).setEmail("ana@estudo.dev").setRole("USER"))
                    .build());
            observer.onCompleted();
        }
    }
}