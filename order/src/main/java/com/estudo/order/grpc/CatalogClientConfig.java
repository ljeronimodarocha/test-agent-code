package com.estudo.order.grpc;

import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.order.observability.GrpcTracing;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente gRPC do order-service para o catalog-service (saga: ReserveStock /
 * ReleaseStock). Deadline aplicado por chamada no OrderService.
 *
 * Host configuravel (Fase 6 / Kubernetes): default "localhost"; em K8s
 * GRPC_SERVICE_CATALOG_HOST=catalog (Service do cluster). Porta fixa 9091.
 */
@Configuration
public class CatalogClientConfig {

    public static final int CATALOG_SERVICE_PORT = 9091;
    public static final long DEADLINE_SECONDS = 2;

    @Value("${grpc.service.catalog.host:localhost}")
    private String catalogHost;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel catalogChannel() {
        return ManagedChannelBuilder.forAddress(catalogHost, CATALOG_SERVICE_PORT)
                .usePlaintext()
                .intercept(new GrpcTracing.TraceClientInterceptor())
                .build();
    }

    @Bean
    public CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub(ManagedChannel catalogChannel) {
        return CatalogServiceGrpc.newBlockingStub(catalogChannel);
    }
}