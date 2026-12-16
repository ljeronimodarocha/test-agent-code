package com.estudo.notification.observability;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.ForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapSetter;
import io.opentelemetry.context.propagation.TextMapPropagator;
import net.devh.boot.grpc.server.serverfactory.GrpcServerConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;

/**
 * Observabilidade de tracing (Fase 6 / Task 03): propaga o contexto de trace
 * (W3C TraceContext) via metadados gRPC, para que os spans cruzem os servicos.
 *
 * - CLIENTE ({@link TraceClientInterceptor}): injeta o "traceparent" do contexto
 *   atual (OTel) em cada chamada gRPC. Adicionado aos ManagedChannel dos clientes.
 * - SERVIDOR ({@link TraceServerInterceptor}): extrai o "traceparent" recebido e
 *   continua o trace (mesmo traceId) iniciando um span filho. Registrado via
 *   GrpcServerConfigurer (net.devh).
 *
 * O bean OpenTelemetry e provado pelo Spring Boot (OpenTelemetryAutoConfiguration,
 * micrometer-tracing-bridge-otel). Tracing habilitado por
 * management.tracing.sampling.probability=1.0 + exporter OTLP.
 */
@Configuration
public class GrpcTracing {

    /** Propagador W3C TraceContext (traceparent/tracestate). */
    public static final TextMapPropagator PROPAGATOR = W3CTraceContextPropagator.getInstance();

    /** Nome do tracer deste servico (distinct por servico). */
    public static final String TRACER_NAME = "estudo-notification";

    @Bean
    public GrpcServerConfigurer tracingServerInterceptor(OpenTelemetry openTelemetry) {
        Tracer tracer = openTelemetry.getTracer(TRACER_NAME);
        return builder -> builder.intercept(new TraceServerInterceptor(tracer));
    }

    /**
     * Interceptor de CLIENTE: grava o traceparent do contexto de trace atual nos
     * metadados da chamada gRPC. Sem contexto ativo, nada e gravado (chamada segue).
     */
    public static class TraceClientInterceptor implements ClientInterceptor {

        @Override
        public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
                MethodDescriptor<ReqT, RespT> method, CallOptions callOptions, Channel next) {
            return new ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(
                    next.newCall(method, callOptions)) {
                @Override
                public void start(ClientCall.Listener<RespT> responseListener, Metadata headers) {
                    PROPAGATOR.inject(Context.current(), null, new MetadataSetter(headers));
                    super.start(responseListener, headers);
                }
            };
        }
    }

    /**
     * Interceptor de SERVIDOR: extrai o traceparent recebido e continua o trace.
     * Inicia um span filho do contexto propagado (mesmo traceId) e o mantem
     * corrente durante os callbacks do call.
     */
    public static class TraceServerInterceptor implements ServerInterceptor {

        private final Tracer tracer;

        public TraceServerInterceptor(Tracer tracer) {
            this.tracer = tracer;
        }

        @Override
        public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
                ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
            Context parent = PROPAGATOR.extract(Context.current(), new MetadataGetter(headers), null);
            Span span = tracer.spanBuilder(call.getMethodDescriptor().getFullMethodName())
                    .setParent(parent)
                    .startSpan();
            ServerCall.Listener<ReqT> listener = next.startCall(call, headers);
            return new TracingListener<>(span, listener);
        }
    }

    /** Mantem o span corrente durante os callbacks e encerra ao concluir/cancelar. */
    static class TracingListener<ReqT> extends ForwardingServerCallListener.SimpleForwardingServerCallListener<ReqT> {

        private final Span span;

        TracingListener(Span span, ServerCall.Listener<ReqT> delegate) {
            super(delegate);
            this.span = span;
        }

        @Override
        public void onMessage(ReqT message) {
            try (Scope ignored = span.makeCurrent()) {
                super.onMessage(message);
            }
        }

        @Override
        public void onHalfClose() {
            try (Scope ignored = span.makeCurrent()) {
                super.onHalfClose();
            }
        }

        @Override
        public void onComplete() {
            try (Scope ignored = span.makeCurrent()) {
                super.onComplete();
            } finally {
                span.end();
            }
        }

        @Override
        public void onCancel() {
            try (Scope ignored = span.makeCurrent()) {
                super.onCancel();
            } finally {
                span.end();
            }
        }
    }

    /** Adapter OTel TextMapSetter sobre Metadata gRPC (ASCII). */
    static final class MetadataSetter implements TextMapSetter<Metadata> {

        private final Metadata metadata;

        MetadataSetter(Metadata metadata) {
            this.metadata = metadata;
        }

        @Override
        public void set(Metadata carrier, String key, String value) {
            this.metadata.put(Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER), value);
        }
    }

    /** Adapter OTel TextMapGetter sobre Metadata gRPC (ASCII). */
    static final class MetadataGetter implements TextMapGetter<Metadata> {

        private final Metadata metadata;

        MetadataGetter(Metadata metadata) {
            this.metadata = metadata;
        }

        @Override
        public Iterable<String> keys(Metadata carrier) {
            // O propagador W3C usa get() para traceparent/tracestate; keys() vazio basta.
            return Collections.emptyList();
        }

        @Override
        public String get(Metadata carrier, String key) {
            return this.metadata.get(Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER));
        }
    }
}