package com.estudo.notification.grpc;

import com.estudo.notification.grpc.NotificationProto.ListNotificationsRequest;
import com.estudo.notification.grpc.NotificationProto.ListNotificationsResponse;
import com.estudo.notification.grpc.NotificationProto.NotificationRecord;
import com.estudo.notification.grpc.NotificationServiceGrpc.NotificationServiceImplBase;
import com.estudo.notification.service.NotificationService;
import net.devh.boot.grpc.server.service.GrpcService;

/**
 * API gRPC do notification-service (ADR-002): ListNotifications devolve o
 * historico de notificacoes simuladas (D-005 opcao (b)).
 */
@GrpcService
public class NotificationGrpcService extends NotificationServiceImplBase {

    private final NotificationService notificationService;

    public NotificationGrpcService(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    public void listNotifications(ListNotificationsRequest request,
                                  io.grpc.stub.StreamObserver<ListNotificationsResponse> observer) {
        try {
            var views = notificationService.list(request.getLimit());
            ListNotificationsResponse.Builder response = ListNotificationsResponse.newBuilder();
            for (var v : views) {
                response.addNotifications(NotificationRecord.newBuilder()
                        .setId(v.id())
                        .setEventType(v.eventType())
                        .setPayload(v.payload())
                        .setStatus(v.status())
                        .setSentAt(v.sentAt())
                        .build());
            }
            observer.onNext(response.build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(e);
        }
    }
}