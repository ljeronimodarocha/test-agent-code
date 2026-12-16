package com.estudo.notification.consumer;

import com.estudo.notification.config.RabbitMqConfig;
import com.estudo.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumo dos eventos de pedido (ADR-003). Recebe o Map publicado pelo
 * order-service via exchange "orders.events". Falhas (payload invalido ou
 * conversao) passam pelo retry com backoff e, apos 3 tentativas, vao para
 * a DLQ "notification.dlq" (defaultRequeueRejected=false).
 */
@Component
public class OrderEventsConsumer {

    private final NotificationService notificationService;

    public OrderEventsConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMqConfig.QUEUE,
            containerFactory = "notificationContainerFactory")
    public void onOrderEvent(Map<String, Object> event) {
        notificationService.processOrderEvent(event);
    }
}