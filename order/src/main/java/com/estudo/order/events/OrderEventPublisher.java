package com.estudo.order.events;

import com.estudo.order.config.RabbitMqConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Publicacao de eventos de pedido no RabbitMQ (ADR-003).
 * order.created (task 02); order.confirmed/order.cancelled ficam prontos
 * para a saga da task 04. Payload JSON simples.
 */
@Component
public class OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCreated(long orderId, long userId, double total) {
        publish(RabbitMqConfig.ROUTING_CREATED, orderId, userId, total, "CREATED");
    }

    public void publishConfirmed(long orderId, long userId, double total) {
        publish(RabbitMqConfig.ROUTING_CONFIRMED, orderId, userId, total, "CONFIRMED");
    }

    public void publishCancelled(long orderId, long userId, double total) {
        publish(RabbitMqConfig.ROUTING_CANCELLED, orderId, userId, total, "CANCELLED");
    }

    private void publish(String routingKey, long orderId, long userId, double total, String state) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", routingKey);
        payload.put("order_id", orderId);
        payload.put("user_id", userId);
        payload.put("total", total);
        payload.put("state", state);
        payload.put("published_at", Instant.now().toString());
        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE, routingKey, payload);
    }
}