package com.estudo.rabbitlab;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

/**
 * Topologia do lab (ADR-003):
 * - exchange topic "lab.events" -> queue "lab.queue" (routing key "order.created")
 * - retry com backoff exponencial (3 tentativas) na consumacao
 * - mensagem que falha apos os retries e rejeitada sem requeue (defaultRequeueRejected=false)
 *   -> dead-letter para "lab.dlx" -> DLQ "lab.dlq".
 */
@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE = "lab.events";
    public static final String EXCHANGE_DLX = "lab.dlx";
    public static final String QUEUE = "lab.queue";
    public static final String QUEUE_DLQ = "lab.dlq";
    public static final String ROUTING_KEY = "order.created";
    public static final String DLQ_ROUTING_KEY = "lab.dlq.key";

    @Bean
    public TopicExchange labEvents() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public TopicExchange labDlx() {
        return new TopicExchange(EXCHANGE_DLX);
    }

    @Bean
    public Queue labQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(EXCHANGE_DLX)
                .deadLetterRoutingKey(DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue labDlq() {
        return QueueBuilder.durable(QUEUE_DLQ).build();
    }

    @Bean
    public Binding labQueueBinding(TopicExchange labEvents, Queue labQueue) {
        return BindingBuilder.bind(labQueue).to(labEvents).with(ROUTING_KEY);
    }

    @Bean
    public Binding dlqBinding(TopicExchange labDlx, Queue labDlq) {
        return BindingBuilder.bind(labDlq).to(labDlx).with(DLQ_ROUTING_KEY);
    }

    /** Retry com backoff exponencial (3 tentativas) usado pelo listener de consumo. */
    @Bean
    public RetryTemplate labRetryTemplate() {
        ExponentialBackOffPolicy backOff = new ExponentialBackOffPolicy();
        backOff.setInitialInterval(500);   // 1a espera: 500ms
        backOff.setMultiplier(2.0);       // 2a espera: 1000ms
        backOff.setMaxInterval(2000);

        RetryTemplate retryTemplate = new RetryTemplate();
        retryTemplate.setRetryPolicy(new SimpleRetryPolicy(3)); // 3 tentativas no total
        retryTemplate.setBackOffPolicy(backOff);
        return retryTemplate;
    }

    /** Factory sem requeue: mensagem que falha definitivamente vai ao dead-letter (DLQ). */
    @Bean
    public SimpleRabbitListenerContainerFactory labContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setDefaultRequeueRejected(false); // falha definitiva -> dead-letter (DLQ)
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        return new RabbitTemplate(connectionFactory);
    }
}