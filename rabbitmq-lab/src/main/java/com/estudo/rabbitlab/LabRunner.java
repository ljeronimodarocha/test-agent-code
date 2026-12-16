package com.estudo.rabbitlab;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Publica 1 mensagem normal e 1 que vai falhar, apos o contexto subir.
 * Aguarda os retries com backoff completarem antes de encerrar o lab.
 */
@Component
public class LabRunner implements ApplicationRunner {

    private final RabbitTemplate rabbitTemplate;

    public LabRunner(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE, RabbitMqConfig.ROUTING_KEY, "lab-hello");
        System.out.println("[publisher] mensagem normal enviada: 'lab-hello' (routing key="
                + RabbitMqConfig.ROUTING_KEY + ")");

        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE, RabbitMqConfig.ROUTING_KEY, "FORCE-FAIL");
        System.out.println("[publisher] mensagem falha enviada: 'FORCE-FAIL' (deve esgotar retries e ir a DLQ)");

        // aguarda retries (500ms + 1000ms) + dead-lettering + consumo da DLQ
        Thread.sleep(8000);
        System.out.println("[lab] conclusao: veja os logs acima; a DLQ '" + RabbitMqConfig.QUEUE_DLQ
                + "' recebeu a mensagem falhada (verificavel tambem na UI/API do RabbitMQ)");
    }
}