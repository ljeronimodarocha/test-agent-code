package com.estudo.payment.grpc;

import com.estudo.payment.grpc.PaymentProto.ChargeRequest;
import com.estudo.payment.grpc.PaymentProto.ChargeResponse;
import com.estudo.payment.grpc.PaymentProto.GetPaymentRequest;
import com.estudo.payment.grpc.PaymentProto.GetPaymentResponse;
import com.estudo.payment.grpc.PaymentProto.ListPaymentsRequest;
import com.estudo.payment.grpc.PaymentProto.ListPaymentsResponse;
import com.estudo.payment.grpc.PaymentProto.Payment;
import com.estudo.payment.grpc.PaymentProto.RefundRequest;
import com.estudo.payment.grpc.PaymentProto.RefundResponse;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import com.estudo.payment.service.PaymentService;
import com.estudo.payment.service.PaymentService.ChargeResult;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.math.BigDecimal;

/** Endpoint gRPC do payment-service (Charge/GetPayment/Refund/ListPayments). */
@GrpcService
public class PaymentGrpcService extends PaymentServiceGrpc.PaymentServiceImplBase {

    private final PaymentService paymentService;

    public PaymentGrpcService(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Override
    public void charge(ChargeRequest request, StreamObserver<ChargeResponse> observer) {
        try {
            ChargeResult result = paymentService.charge(request.getOrderId(),
                    BigDecimal.valueOf(request.getAmount()), request.getIdempotencyKey());
            observer.onNext(ChargeResponse.newBuilder()
                    .setPayment(toProto(result.payment()))
                    .setDeduplicated(result.deduplicated())
                    .build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getPayment(GetPaymentRequest request, StreamObserver<GetPaymentResponse> observer) {
        try {
            observer.onNext(GetPaymentResponse.newBuilder()
                    .setPayment(toProto(paymentService.get(request.getOrderId()))).build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void refund(RefundRequest request, StreamObserver<RefundResponse> observer) {
        try {
            observer.onNext(RefundResponse.newBuilder()
                    .setPayment(toProto(paymentService.refund(request.getOrderId()))).build());
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            observer.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void listPayments(ListPaymentsRequest request, StreamObserver<ListPaymentsResponse> observer) {
        try {
            ListPaymentsResponse.Builder builder = ListPaymentsResponse.newBuilder();
            for (com.estudo.payment.domain.Payment payment : paymentService.listAll()) {
                builder.addPayments(toProto(payment));
            }
            observer.onNext(builder.build());
            observer.onCompleted();
        } catch (Exception e) {
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private Payment toProto(com.estudo.payment.domain.Payment payment) {
        return Payment.newBuilder()
                .setId(payment.getId())
                .setOrderId(payment.getOrderId())
                .setAmount(payment.getAmount().doubleValue())
                .setStatus(payment.getStatus())
                .setIdempotencyKey(payment.getIdempotencyKey())
                .build();
    }
}