package com.estudo.gateway.observability;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapSetter;
import io.opentelemetry.context.propagation.TextMapPropagator;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import org.springframework.context.annotation.Configuration;

/**
 * Observabilidade de tracing (Fase 6 / Task 03): propaga o contexto de trace
 * (W3C TraceContext) via metadados gRPC, para que os spans cruzem os servicos.
 *
 * O gateway eh apenas CLIENTE gRPC (sem servidor gRPC — borda REST), entao aqui
 * so existe o interceptor de cliente: injeta o "traceparent" do contexto atual
 * (OTel) em cada chamada gRPC. O trace do HTTP de entrada eh criado pela
 * observacao do Spring Cloud Gateway (Micrometer Observation).
 *
 * Adicionado aos ManagedChannel em {@code com.estudo.gateway.config.GrpcClientConfig}.
 * Tracing habilitado por management.tracing.sampling.probability=1.0 + exporter OTLP.
 */
@Configuration
public class GrpcTracing {

    /** Propagador W3C TraceContext (traceparent/tracestate). */
    public static final TextMapPropagator PROPAGATOR = W3CTraceContextPropagator.getInstance();

    /** Nome do tracer deste servico (distinct por servico). */
    public static final String TRACER_NAME = "estudo-gateway";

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
}