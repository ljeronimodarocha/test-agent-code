package com.estudo.monolith.service;

import com.estudo.monolith.grpc.GrpcClientConfig;
import com.estudo.notification.grpc.NotificationProto.ListNotificationsRequest;
import com.estudo.notification.grpc.NotificationServiceGrpc;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Notificacoes do monolito apos a extracao (Fase 3 / Task 05): a simulacao
 * de envio e a persistencia vivem no notification-service (consome eventos
 * do RabbitMQ, ADR-009 + D-005 opcao (b)). O monolito so delega a consulta
 * do historico via gRPC ListNotifications (9095).
 */
@Service
public class NotificationService {

    public record NotificationView(long id, String eventType, String payload, String status, Instant sentAt) {
    }

    private final NotificationServiceGrpc.NotificationServiceBlockingStub notificationStub;

    public NotificationService(NotificationServiceGrpc.NotificationServiceBlockingStub notificationStub) {
        this.notificationStub = notificationStub;
    }

    /** Historico de notificacoes (mais recentes primeiro); limit <= 0 = sem limite. */
    public List<NotificationView> list(int limit) {
        return notificationStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS)
                .listNotifications(ListNotificationsRequest.newBuilder().setLimit(limit).build())
                .getNotificationsList()
                .stream()
                .map(n -> new NotificationView(n.getId(), n.getEventType(), n.getPayload(),
                        n.getStatus(), Instant.parse(n.getSentAt())))
                .toList();
    }
}