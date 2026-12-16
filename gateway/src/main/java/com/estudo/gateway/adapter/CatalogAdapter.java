package com.estudo.gateway.adapter;

import com.estudo.catalog.grpc.CatalogProto.CreateProductRequest;
import com.estudo.catalog.grpc.CatalogProto.DeleteProductRequest;
import com.estudo.catalog.grpc.CatalogProto.GetProductRequest;
import com.estudo.catalog.grpc.CatalogProto.ListProductsRequest;
import com.estudo.catalog.grpc.CatalogProto.Product;
import com.estudo.catalog.grpc.CatalogProto.UpdateProductRequest;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.gateway.config.GrpcClientConfig;
import com.estudo.gateway.security.TokenService;
import com.estudo.gateway.support.RestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Tradus REST->gRPC do catalog-service (Fase 4 / Task 01): CRUD de produtos
 * vira chamadas gRPC (ListProducts/GetProduct/CreateProduct/UpdateProduct/
 * DeleteProduct, deadline 2s). A resposta volta como JSON, espelhando o
 * CatalogController do monolito. Rotas publicas (sem auth) nesta task.
 */
@Component
public class CatalogAdapter extends AbstractRestAdapter {

    private final CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    public CatalogAdapter(RestSupport support, TokenService tokenService,
                          CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub) {
        super(support, tokenService);
        this.catalogStub = catalogStub;
    }

    @Override
    public Map<String, Function<ServerWebExchange, Mono<Void>>> handlers() {
        return Map.of(
                "products-list", this::list,
                "products-get", this::get,
                "products-create", this::create,
                "products-update", this::update,
                "products-delete", this::delete);
    }

    private Mono<Void> list(ServerWebExchange exchange) {
        return Mono.fromCallable(() -> propagate(catalogStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .listProducts(ListProductsRequest.newBuilder().setPage(0).setPageSize(100).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK,
                        response.getProductsList().stream().map(this::toView).toList()));
    }

    private Mono<Void> get(ServerWebExchange exchange) {
        long id = lastPathSegmentLong(exchange);
        return Mono.fromCallable(() -> propagate(catalogStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .getProduct(GetProductRequest.newBuilder().setId(id).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> support.writeJson(exchange, HttpStatus.OK, toView(response.getProduct())));
    }

    private Mono<Void> create(ServerWebExchange exchange) {
        return support.jsonBody(exchange).flatMap(body -> {
            CreateProductRequest.Builder request = CreateProductRequest.newBuilder()
                    .setName(requiredText(body, "name"))
                    .setDescription(descriptionOf(body))
                    .setPrice(requiredNumber(body, "price"))
                    .setStock((int) requiredNumber(body, "stock"));
            return Mono.fromCallable(() -> propagate(catalogStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                    .createProduct(request.build()))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(response -> support.writeJson(exchange, HttpStatus.OK, toView(response.getProduct())));
        });
    }

    private Mono<Void> update(ServerWebExchange exchange) {
        long id = lastPathSegmentLong(exchange);
        return support.jsonBody(exchange).flatMap(body -> {
            UpdateProductRequest.Builder request = UpdateProductRequest.newBuilder()
                    .setId(id)
                    .setName(requiredText(body, "name"))
                    .setDescription(descriptionOf(body))
                    .setPrice(requiredNumber(body, "price"))
                    .setStock((int) requiredNumber(body, "stock"));
            return Mono.fromCallable(() -> propagate(catalogStub
                    .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                    .updateProduct(request.build()))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(response -> support.writeJson(exchange, HttpStatus.OK, toView(response.getProduct())));
        });
    }

    private Mono<Void> delete(ServerWebExchange exchange) {
        long id = lastPathSegmentLong(exchange);
        return Mono.fromCallable(() -> propagate(catalogStub
                .withDeadlineAfter(GrpcClientConfig.DEADLINE_SECONDS, TimeUnit.SECONDS), exchange)
                .deleteProduct(DeleteProductRequest.newBuilder().setId(id).build()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(response -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("deleted", response.getDeleted());
                    body.put("id", response.getId());
                    return support.writeJson(exchange, HttpStatus.OK, body);
                });
    }

    private String descriptionOf(JsonNode body) {
        String description = body.path("description").asText(null);
        return description == null ? "" : description;
    }

    private Map<String, Object> toView(Product product) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", product.getId());
        map.put("name", product.getName());
        map.put("description", product.getDescription().isEmpty() ? null : product.getDescription());
        map.put("price", BigDecimal.valueOf(product.getPrice()));
        map.put("category", product.getCategory());
        map.put("stock", product.getStock());
        return map;
    }
}