package com.estudo.gateway.adapter;

import com.estudo.gateway.config.GrpcClientConfig;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.support.RestSupport;
import com.estudo.notification.grpc.NotificationServiceGrpc;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Tradus REST->gRPC do notification-service (Fase 4 / Task 01): GET
 * /notifications?limit=N vira a chamada gRPC ListNotifications (deadline 2s).
 * O userId vem do Bearer token (rota protegida). A resposta volta como JSON,
 * espelhando o NotificationController do monolito.
 */
@Component
public class NotificationAdapter extends AbstractRestAdapter {

    private final NotificationServiceGrpc.NotificationServiceBlockingStub notificationStub;

    public NotificationAdapter(RestSupport support, TokenService tokenService,
                               NotificationServiceGrpc.NotificationServiceBlockingStub notificationStub) {
        super(support, tokenService);
        this.notificationStub = notificationStub;
    }

    @Override
    public Map<String, Function<ServerWebExchange, Mono<Void>>> handlers() {
        return Map.of("notifications-list", this::list);
    }

    private Mono<Void> list(ServerWebExchange exchange) {
        userId(exchange); // rota protegida: exige token valido
        int limit = Integer.parseInt(exchange.getRequest().getQueryParams()
                .getFirst("limit") == null ? "0"
                : exchange.getRequest().getQueryParams().getFirst("limit"));
        return Mono.fromCallable(() -> propagate(notificationStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .listNotifications(com.estudo.notification.grpc.NotificationProto
                        .ListNotificationsRequest.newBuilder().setLimit(limit).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        response.getNotificationsList().stream().map(this::toView).toList()));
    }

    private Map<String, Object> toView(com.estudo.notification.grpc.NotificationProto.NotificationRecord n) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", n.getId());
        view.put("eventType", n.getEventType());
        view.put("payload", n.getPayload());
        view.put("status", n.getStatus());
        view.put("sentAt", Instant.parse(n.getSentAt()));
        return view;
    }
}