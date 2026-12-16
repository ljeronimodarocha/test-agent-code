package com.estudo.rabbitlab;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;

/**
 * Consome a queue principal com retry/backoff (RetryTemplate com backoff exponencial).
 * Mensagens com "FORCE-FAIL" lancam erro; esgotadas as tentativas, a excecao propaga
 * e a mensagem e rejeitada sem requeue -> vai para a DLQ.
 */
@Component
public class LabListener {

    private final RetryTemplate retryTemplate;

    public LabListener(RetryTemplate labRetryTemplate) {
        this.retryTemplate = labRetryTemplate;
    }

    @RabbitListener(queues = RabbitMqConfig.QUEUE, containerFactory = "labContainerFactory")
    public void consume(String message) {
        retryTemplate.execute(context -> {
            if (message.contains("FORCE-FAIL")) {
                System.out.println("[consumer] tentativa falhou (forcar erro): " + message);
                throw new IllegalStateException("falha forçada na mensagem: " + message);
            }
            System.out.println("[consumer] mensagem consumida: " + message);
            return null;
        });
    }
}