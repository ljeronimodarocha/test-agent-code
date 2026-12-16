package com.estudo.order.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exchange de eventos de pedido (ADR-003). Routing keys:
 * order.created / order.confirmed / order.cancelled.
 * O notification-service (task 05) liga uma fila a "order.*".
 */
@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE = "orders.events";

    public static final String ROUTING_CREATED = "order.created";
    public static final String ROUTING_CONFIRMED = "order.confirmed";
    public static final String ROUTING_CANCELLED = "order.cancelled";

    @Bean
    public TopicExchange ordersEventsExchange() {
        return new TopicExchange(EXCHANGE);
    }
}