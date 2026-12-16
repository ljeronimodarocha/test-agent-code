package com.estudo.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.MessagingMessageConverter;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

/**
 * Topologia de consumo do notification-service (ADR-003/009 + task 05).
 * - Consome o exchange "orders.events" (publicado pelo order-service) com
 *   topic por evento: order.created / order.confirmed / order.cancelled.
 * - Fila "notification.queue" com retry de consumo (3 tentativas, backoff
 *   exponencial 500ms x2, max 2s).
 * - Falha definitiva (apos os retries) -> rejeitada SEM requeue
 *   (defaultRequeueRejected=false) -> dead-letter "notification.dlx" ->
 *   DLQ "notification.dlq" (extra didatico da task 05).
 */
@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE = "orders.events";
    public static final String EXCHANGE_DLX = "notification.dlx";
    public static final String QUEUE = "notification.queue";
    public static final String QUEUE_DLQ = "notification.dlq";
    public static final String ROUTING_CREATED = "order.created";
    public static final String ROUTING_CONFIRMED = "order.confirmed";
    public static final String ROUTING_CANCELLED = "order.cancelled";
    public static final String DLQ_ROUTING_KEY = "notification.dlq.key";

    /** Redeclaração idempotente do exchange ja existente (declarado pelo order-service). */
    @Bean
    public TopicExchange ordersEventsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public TopicExchange notificationDlx() {
        return new TopicExchange(EXCHANGE_DLX);
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(EXCHANGE_DLX)
                .deadLetterRoutingKey(DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue notificationDlq() {
        return QueueBuilder.durable(QUEUE_DLQ).build();
    }

    /** Topic por evento (passo 1 da task): uma binding por routing key. */
    @Bean
    public Binding createdBinding(TopicExchange ordersEventsExchange, Queue notificationQueue) {
        return BindingBuilder.bind(notificationQueue).to(ordersEventsExchange).with(ROUTING_CREATED);
    }

    @Bean
    public Binding confirmedBinding(TopicExchange ordersEventsExchange, Queue notificationQueue) {
        return BindingBuilder.bind(notificationQueue).to(ordersEventsExchange).with(ROUTING_CONFIRMED);
    }

    @Bean
    public Binding cancelledBinding(TopicExchange ordersEventsExchange, Queue notificationQueue) {
        return BindingBuilder.bind(notificationQueue).to(ordersEventsExchange).with(ROUTING_CANCELLED);
    }

    @Bean
    public Binding dlqBinding(TopicExchange notificationDlx, Queue notificationDlq) {
        return BindingBuilder.bind(notificationDlq).to(notificationDlx).with(DLQ_ROUTING_KEY);
    }

    /** Retry com backoff exponencial (3 tentativas) usado pelo listener de consumo. */
    @Bean
    public RetryTemplate notificationRetryTemplate() {
        ExponentialBackOffPolicy backOff = new ExponentialBackOffPolicy();
        backOff.setInitialInterval(500);   // 1a espera: 500ms
        backOff.setMultiplier(2.0);       // 2a espera: 1000ms
        backOff.setMaxInterval(2000);

        RetryTemplate retryTemplate = new RetryTemplate();
        retryTemplate.setRetryPolicy(new SimpleRetryPolicy(3)); // 3 tentativas no total
        retryTemplate.setBackOffPolicy(backOff);
        return retryTemplate;
    }

    /**
     * Factory com retry + sem requeue: falha definitiva vai ao dead-letter (DLQ).
     * O payload (LinkedHashMap serializado via JDK pelo order-service) exige
     * entrada na lista de confianca de deserializacao do Spring AMQP 3.x
     * (Number/String/primitivos ja sao confiados por padrao). A property
     * spring.amqp.deserialization.trust.all NAO funciona via application.properties
     * (SerializationUtils le System.getProperty/getenv diretamente) — por isso
     * a configuracao eh feita aqui, no converter.
     */
    @Bean
    public SimpleRabbitListenerContainerFactory notificationContainerFactory(
            ConnectionFactory connectionFactory, RetryTemplate notificationRetryTemplate) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setRetryTemplate(notificationRetryTemplate);
        factory.setDefaultRequeueRejected(false); // falha definitiva -> dead-letter (DLQ)

        SimpleMessageConverter payloadConverter = new SimpleMessageConverter();
        // A serializacao JDK grava a hierarquia de classes: o descriptor do
        // LinkedHashMap inclui o superclass HashMap. Precisamos confiar em ambos.
        payloadConverter.addAllowedListPatterns("java.util.LinkedHashMap", "java.util.HashMap");
        MessagingMessageConverter messageConverter = new MessagingMessageConverter();
        messageConverter.setPayloadConverter(payloadConverter);
        factory.setMessageConverter(messageConverter);
        return factory;
    }
}