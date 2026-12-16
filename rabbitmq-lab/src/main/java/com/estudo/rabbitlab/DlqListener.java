package com.estudo.rabbitlab;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Consome a DLQ e registra as mensagens que falharam definitivamente. */
@Component
public class DlqListener {

    @RabbitListener(queues = RabbitMqConfig.QUEUE_DLQ)
    public void consumeDlq(String message) {
        System.out.println("[dlq] mensagem recebida na DLQ: " + message);
    }
}