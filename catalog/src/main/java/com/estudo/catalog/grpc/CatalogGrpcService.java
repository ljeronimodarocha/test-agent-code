package com.estudo.catalog.grpc;

import com.estudo.catalog.grpc.CatalogProto.CreateProductRequest;
import com.estudo.catalog.grpc.CatalogProto.CreateProductResponse;
import com.estudo.catalog.grpc.CatalogProto.DeleteProductRequest;
import com.estudo.catalog.grpc.CatalogProto.DeleteProductResponse;
import com.estudo.catalog.grpc.CatalogProto.GetProductRequest;
import com.estudo.catalog.grpc.CatalogProto.GetProductResponse;
import com.estudo.catalog.grpc.CatalogProto.ListProductsRequest;
import com.estudo.catalog.grpc.CatalogProto.ListProductsResponse;
import com.estudo.catalog.grpc.CatalogProto.Product;
import com.estudo.catalog.grpc.CatalogProto.ReleaseStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReleaseStockResponse;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockResponse;
import com.estudo.catalog.grpc.CatalogProto.UpdateProductRequest;
import com.estudo.catalog.grpc.CatalogProto.UpdateProductResponse;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.catalog.service.CatalogService;
import com.estudo.catalog.service.CatalogService.PageResult;
import com.estudo.catalog.service.CatalogService.ProductView;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.math.BigDecimal;

/** Endpoint gRPC do catalog-service (CRUD + ReserveStock/ReleaseStock). */
@GrpcService
public class CatalogGrpcService extends CatalogServiceGrpc.CatalogServiceImplBase {

    private final CatalogService catalogService;

    public CatalogGrpcService(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @Override
    public void listProducts(ListProductsRequest request, StreamObserver<ListProductsResponse> observer) {
        try {
            PageResult result = catalogService.list(request.getPage(), request.getPageSize());
            ListProductsResponse.Builder builder = ListProductsResponse.newBuilder()
                    .setPage(result.page())
                    .setPageSize(result.pageSize())
                    .setTotal((int) result.total());
            for (ProductView view : result.products()) {
                builder.addProducts(toProto(view));
            }
            observer.onNext(builder.build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getProduct(GetProductRequest request, StreamObserver<GetProductResponse> observer) {
        try {
            observer.onNext(GetProductResponse.newBuilder()
                    .setProduct(toProto(catalogService.get(request.getId())))
                    .build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void createProduct(CreateProductRequest request, StreamObserver<CreateProductResponse> observer) {
        try {
            ProductView view = catalogService.create(request.getName(), request.getDescription(),
                    BigDecimal.valueOf(request.getPrice()), request.getCategory(), request.getStock());
            observer.onNext(CreateProductResponse.newBuilder().setProduct(toProto(view)).build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void updateProduct(UpdateProductRequest request, StreamObserver<UpdateProductResponse> observer) {
        try {
            ProductView view = catalogService.update(request.getId(), request.getName(),
                    request.getDescription(), BigDecimal.valueOf(request.getPrice()), request.getStock());
            observer.onNext(UpdateProductResponse.newBuilder().setProduct(toProto(view)).build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void deleteProduct(DeleteProductRequest request, StreamObserver<DeleteProductResponse> observer) {
        try {
            boolean deleted = catalogService.delete(request.getId());
            observer.onNext(DeleteProductResponse.newBuilder()
                    .setDeleted(deleted)
                    .setId(request.getId())
                    .build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void reserveStock(ReserveStockRequest request, StreamObserver<ReserveStockResponse> observer) {
        try {
            boolean reserved = catalogService.reserveStock(request.getProductId(), request.getQuantity());
            observer.onNext(ReserveStockResponse.newBuilder()
                    .setReserved(reserved)
                    .setProductId(request.getProductId())
                    .setQuantity(request.getQuantity())
                    .build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void releaseStock(ReleaseStockRequest request, StreamObserver<ReleaseStockResponse> observer) {
        try {
            boolean released = catalogService.releaseStock(request.getProductId(), request.getQuantity());
            observer.onNext(ReleaseStockResponse.newBuilder()
                    .setReleased(released)
                    .setProductId(request.getProductId())
                    .setQuantity(request.getQuantity())
                    .build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private Product toProto(ProductView view) {
        return Product.newBuilder()
                .setId(view.id())
                .setName(view.name())
                .setDescription(view.description() == null ? "" : view.description())
                .setPrice(view.price().doubleValue())
                .setCategory(view.category())
                .setStock(view.stock())
                .build();
    }
}