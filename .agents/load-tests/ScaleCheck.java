import com.estudo.catalog.grpc.CatalogProto.GetProductRequest;
import com.estudo.catalog.grpc.CatalogProto.GetProductResponse;
import com.estudo.catalog.grpc.CatalogProto.ListProductsRequest;
import com.estudo.catalog.grpc.CatalogProto.ListProductsResponse;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.util.concurrent.TimeUnit;

/**
 * Verificacao de ESCALA ISOLADA do catalog (Fase 5 / Task 05, criterio 3):
 * duas replicas do catalog-service (9091 e 9096) compartilhando o mesmo
 * Postgres/Redis, sem mexer nos demais servicos. Leitura de ambas as
 * replicas deve retornar os mesmo dados (mesma fonte de dados).
 */
public class ScaleCheck {

    public static void main(String[] args) throws Exception {
        check("replica-1", 9091);
        check("replica-2", 9096);
        System.out.println("ESCALA OK: ambas as replicas do catalog servindo leituras");
    }

    static void check(String name, int port) throws Exception {
        ManagedChannel channel = ManagedChannelBuilder.forAddress("localhost", port)
                .usePlaintext().build();
        CatalogServiceGrpc.CatalogServiceBlockingStub stub =
                CatalogServiceGrpc.newBlockingStub(channel);

        ListProductsResponse list = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listProducts(ListProductsRequest.newBuilder().setPage(0).setPageSize(20).build());
        GetProductResponse get = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getProduct(GetProductRequest.newBuilder().setId(3).build());

        System.out.printf("%s (porta %d): ListProducts total=%d | GetProduct id=3 -> %s (stock=%d)%n",
                name, port, list.getTotal(), get.getProduct().getName(), get.getProduct().getStock());
        channel.shutdown();
    }
}