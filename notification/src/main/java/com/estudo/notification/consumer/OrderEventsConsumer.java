package com.estudo.notification.consumer;

import com.estudo.notification.config.RabbitMqConfig;
import com.estudo.notification.observability.GrpcTracing;
import com.estudo.notification.service.NotificationService;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Consumo dos eventos de pedido (ADR-003). Recebe o Map publicado pelo
 * order-service via exchange "orders.events". Falhas (payload invalido ou
 * conversao) passam pelo retry com backoff e, apos 3 tentativas, vao para
 * a DLQ "notification.dlq" (defaultRequeueRejected=false).
 *
 * Fase 6 / Task 03 (tracing): o trace context (W3C traceparent/tracestate) eh
 * extraido dos headers AMQP do evento e o processamento roda num span filho —
 * assim o trace do checkout cruza ate o notification-service (salto assincrono
 * via RabbitMQ). Eventos sem headers (publicados antes desta mudanca) seguem
 * com contexto root, sem quebra do processamento.
 */
@Component
public class OrderEventsConsumer {

    private final NotificationService notificationService;
    private final Tracer tracer;

    public OrderEventsConsumer(NotificationService notificationService, OpenTelemetry openTelemetry) {
        this.notificationService = notificationService;
        this.tracer = openTelemetry.getTracer(GrpcTracing.TRACER_NAME);
    }

    @RabbitListener(queues = RabbitMqConfig.QUEUE,
            containerFactory = "notificationContainerFactory")
    public void onOrderEvent(Map<String, Object> event,
                             @Header(value = "traceparent", required = false) String traceParent,
                             @Header(value = "tracestate", required = false) String traceState) {
        Map<String, String> headers = new HashMap<>();
        if (traceParent != null) {
            headers.put("traceparent", traceParent);
        }
        if (traceState != null) {
            headers.put("tracestate", traceState);
        }
        // Continua o trace do publisher (order-service) a partir dos headers.
        Context parent = GrpcTracing.PROPAGATOR.extract(Context.current(), headers, MapGetter.INSTANCE);
        String eventType = String.valueOf(event.get("event"));
        Span span = tracer.spanBuilder("notification.order-event")
                .setParent(parent)
                .startSpan();
        try (Scope ignored = span.makeCurrent()) {
            notificationService.processOrderEvent(event);
        } finally {
            span.end();
        }
    }

    /** Adapter TextMapGetter sobre o Map de headers W3C recebidos. */
    static final class MapGetter implements TextMapGetter<Map<String, String>> {

        static final MapGetter INSTANCE = new MapGetter();

        @Override
        public Iterable<String> keys(Map<String, String> carrier) {
            return carrier.keySet();
        }

        @Override
        public String get(Map<String, String> carrier, String key) {
            return carrier.get(key);
        }
    }
}