package com.estudo.monolith.service;

import com.estudo.catalog.grpc.CatalogProto.CreateProductRequest;
import com.estudo.catalog.grpc.CatalogProto.CreateProductResponse;
import com.estudo.catalog.grpc.CatalogProto.DeleteProductRequest;
import com.estudo.catalog.grpc.CatalogProto.GetProductRequest;
import com.estudo.catalog.grpc.CatalogProto.ListProductsRequest;
import com.estudo.catalog.grpc.CatalogProto.ListProductsResponse;
import com.estudo.catalog.grpc.CatalogProto.Product;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockRequest;
import com.estudo.catalog.grpc.CatalogProto.UpdateProductRequest;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import io.grpc.StatusRuntimeException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Catalogo do monolito apos a extracao (Fase 2 / Task 02): tudo delega ao
 * catalog-service via gRPC (chamada sincrona com deadline). O monolito nao
 * acessa mais o banco de catalogo (products/categories/stock removidos).
 */
@Service
public class CatalogService {

    private static final long DEADLINE_SECONDS = 2;

    private final CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    public CatalogService(CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub) {
        this.catalogStub = catalogStub;
    }

    public record ProductView(long id, String name, String description,
                              BigDecimal price, String category, int stock) {
    }

    public List<ProductView> list() {
        ListProductsResponse response = call(() -> catalogStub
                .withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .listProducts(ListProductsRequest.newBuilder()
                        .setPage(0).setPageSize(100).build()));
        return response.getProductsList().stream()
                .map(this::toView)
                .toList();
    }

    public ProductView get(long id) {
        return toView(call(() -> catalogStub
                .withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .getProduct(GetProductRequest.newBuilder().setId(id).build())).getProduct());
    }

    public ProductView create(String name, String description, BigDecimal price, int stock) {
        Product product = call(() -> catalogStub
                .withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .createProduct(CreateProductRequest.newBuilder()
                        .setName(name).setDescription(description == null ? "" : description)
                        .setPrice(price.doubleValue()).setStock(stock).build())).getProduct();
        return toView(product);
    }

    public ProductView update(long id, String name, String description, BigDecimal price, int stock) {
        Product product = call(() -> catalogStub
                .withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .updateProduct(UpdateProductRequest.newBuilder()
                        .setId(id).setName(name)
                        .setDescription(description == null ? "" : description)
                        .setPrice(price.doubleValue()).setStock(stock).build())).getProduct();
        return toView(product);
    }

    public boolean delete(long id) {
        return call(() -> catalogStub
                .withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .deleteProduct(DeleteProductRequest.newBuilder().setId(id).build())).getDeleted();
    }

    /** Reserva de estoque (preparacao para a saga da Fase 3, ADR-006). */
    public boolean reserveStock(long productId, int quantity) {
        return call(() -> catalogStub
                .withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS)
                .reserveStock(ReserveStockRequest.newBuilder()
                        .setProductId(productId).setQuantity(quantity).build())).getReserved();
    }

    private <T> T call(java.util.function.Supplier<T> invocation) {
        try {
            return invocation.get();
        } catch (StatusRuntimeException e) {
            throw new GrpcServiceException(
                    "catalog-service falhou: " + e.getStatus().getCode() + " " + e.getStatus().getDescription(), e);
        }
    }

    private ProductView toView(Product product) {
        return new ProductView(product.getId(), product.getName(),
                product.getDescription().isEmpty() ? null : product.getDescription(),
                BigDecimal.valueOf(product.getPrice()), product.getCategory(), product.getStock());
    }
}