package com.estudo.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.estudo.notification.domain.Notification;
import com.estudo.notification.repo.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Regras do notification-service (ADR-009 + D-005 opcao (b)):
 * consome eventos de pedido, simula o envio (log/console) E persiste o
 * historico em notifications (consultavel via gRPC ListNotifications).
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public record NotificationView(long id, String eventType, String payload, String status, String sentAt) {
    }

    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Processa um evento de pedido: valida, simula envio (log) e persiste.
     * Payload invalido (sem event/order_id) -> excecao -> retry -> DLQ.
     */
    public void processOrderEvent(Map<String, Object> event) {
        Object eventType = event.get("event");
        Object orderId = event.get("order_id");
        Object userId = event.get("user_id");
        if (eventType == null || orderId == null || userId == null) {
            throw new IllegalArgumentException("evento invalido (faltam event/order_id/user_id): " + event);
        }

        String message = switch (eventType.toString()) {
            case "order.confirmed" -> "Pedido confirmado: id=" + orderId + " user=" + userId
                    + " total=" + event.get("total");
            case "order.cancelled" -> "Pedido cancelado: id=" + orderId + " user=" + userId
                    + " total=" + event.get("total");
            default -> "Evento de pedido: " + eventType + " id=" + orderId;
        };

        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            payload = String.valueOf(event);
        }

        notificationRepository.save(new Notification(eventType.toString(), payload, "SENT"));
        log.info("[notification] enviada (simulada): {}", message);
    }

    /** Historico (mais recentes primeiro), com limite opcional (0 = sem limite). */
    public List<NotificationView> list(int limit) {
        List<Notification> all = notificationRepository.findAllByOrderBySentAtDesc();
        List<Notification> limited = limit > 0 ? all.stream().limit(limit).toList() : all;
        return limited.stream()
                .map(n -> new NotificationView(n.getId(), n.getEventType(), n.getPayload(),
                        n.getStatus(), n.getSentAt().toString()))
                .toList();
    }
}