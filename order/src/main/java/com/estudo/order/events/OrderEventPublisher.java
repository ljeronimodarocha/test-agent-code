package com.estudo.order.events;

import com.estudo.order.config.RabbitMqConfig;
import com.estudo.order.observability.GrpcTracing;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapSetter;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Publicacao de eventos de pedido no RabbitMQ (ADR-003).
 * order.created (task 02); order.confirmed/order.cancelled ficam prontos
 * para a saga da task 04. Payload JSON simples.
 *
 * Fase 6 / Task 03 (tracing): o contexto de trace (W3C traceparent/tracestate)
 * eh propagado nos HEADERS AMQP de cada evento — o salto assincrono
 * (order -> RabbitMQ -> notification) precisa dele para o trace do checkout
 * cruzar ate o notification-service. A publicacao acontece dentro do escopo do
 * span do servidor gRPC do order (TracingListener), entao Context.current()
 * carrega o span ativo.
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
        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE, routingKey, payload, message -> {
            // Injeta traceparent/tracestate nos headers AMQP (propagacao do trace
            // no salto assincrono via RabbitMQ — Fase 6 / Task 03). A assinatura
            // eh inject(Context, C carrier, TextMapSetter<C> setter): o carrier e
            // o Message (o setter escreve nos headers dele) e o setter e o
            // AmqpHeaderSetter. (Passar o setter no lugar do carrier deixava o
            // setter null e o inject retornava sem escrever o traceparent.)
            GrpcTracing.PROPAGATOR.inject(Context.current(), message, new AmqpHeaderSetter(message));
            return message;
        });
    }

    /** Adapter OTel TextMapSetter sobre os headers do Message AMQP. */
    static final class AmqpHeaderSetter implements TextMapSetter<Message> {

        private final Message message;

        AmqpHeaderSetter(Message message) {
            this.message = message;
        }

        @Override
        public void set(Message carrier, String key, String value) {
            carrier.getMessageProperties().setHeader(key, value);
        }
    }
}