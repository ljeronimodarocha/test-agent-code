package com.estudo.order.service;

import com.estudo.catalog.grpc.CatalogProto.ReleaseStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReleaseStockResponse;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockRequest;
import com.estudo.catalog.grpc.CatalogProto.ReserveStockResponse;
import com.estudo.catalog.grpc.CatalogServiceGrpc;
import com.estudo.order.domain.Order;
import com.estudo.order.domain.OrderItem;
import com.estudo.order.events.OrderEventPublisher;
import com.estudo.order.repo.OrderEventRepository;
import com.estudo.order.repo.OrderItemRepository;
import com.estudo.order.repo.OrderRepository;
import com.estudo.order.service.OrderService.ItemView;
import com.estudo.payment.grpc.PaymentProto.ChargeRequest;
import com.estudo.payment.grpc.PaymentProto.ChargeResponse;
import com.estudo.payment.grpc.PaymentProto.Payment;
import com.estudo.payment.grpc.PaymentProto.RefundRequest;
import com.estudo.payment.grpc.PaymentProto.RefundResponse;
import com.estudo.payment.grpc.PaymentServiceGrpc;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Teste unitario da publicacao POS-COMMIT da saga (Fase 11 / task 03, D-027
 * opcao (b)). Cobre:
 * - create feliz: order.created e order.confirmed publicados DEPOIS do commit
 *   de cada transicao (InOrder: commit -> publish -> commit -> publish).
 * - rollback: falha no meio da transicao do PENDING -> rollback e NENHUM evento
 *   publicado (sem fantasma).
 * - saga com falha de charge: compensacao (releaseStock, sem refund) e
 *   order.cancelled publicado apos o commit do CANCELLED.
 *
 * Padrao do modulo: JUnit puro + Mockito (mesma familia dos testes de contrato
 * em order/src/test/.../contract/). TransactionTemplate real sobre um
 * PlatformTransactionManager mockado — o que e verificado eh a ORDENACAO
 * (commit antes de cada publicacao; rollback sem publicacao), nao o banco.
 */
class OrderServicePostCommitTest {

    private OrderRepository orderRepository;
    private OrderItemRepository orderItemRepository;
    private OrderEventRepository orderEventRepository;
    private OrderEventPublisher eventPublisher;
    private PlatformTransactionManager transactionManager;
    private TransactionStatus transactionStatus;
    private TransactionTemplate transactionTemplate;

    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStubReady;
    private PaymentServiceGrpc.PaymentServiceBlockingStub paymentStub;
    private PaymentServiceGrpc.PaymentServiceBlockingStub paymentStubReady;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        orderItemRepository = mock(OrderItemRepository.class);
        orderEventRepository = mock(OrderEventRepository.class);
        eventPublisher = mock(OrderEventPublisher.class);
        transactionManager = mock(PlatformTransactionManager.class);
        transactionStatus = new SimpleTransactionStatus();
        transactionTemplate = new TransactionTemplate(transactionManager);
        when(transactionManager.getTransaction(any())).thenReturn(transactionStatus);

        // chain de stubs gRPC: withDeadlineAfter -> withCallCredentials -> rpc
        catalogStub = mock(CatalogServiceGrpc.CatalogServiceBlockingStub.class);
        catalogStubReady = mock(CatalogServiceGrpc.CatalogServiceBlockingStub.class);
        when(catalogStub.withDeadlineAfter(anyLong(), any())).thenReturn(catalogStubReady);
        when(catalogStubReady.withCallCredentials(any())).thenReturn(catalogStubReady);
        paymentStub = mock(PaymentServiceGrpc.PaymentServiceBlockingStub.class);
        paymentStubReady = mock(PaymentServiceGrpc.PaymentServiceBlockingStub.class);
        when(paymentStub.withDeadlineAfter(anyLong(), any())).thenReturn(paymentStubReady);
        when(paymentStubReady.withCallCredentials(any())).thenReturn(paymentStubReady);

        // persistencia do PENDING: order com id 42 + 1 item
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 42L);
            return order;
        });
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderItemRepository.findByOrderId(anyLong()))
                .thenReturn(List.of(new OrderItem(42L, 3L, "Mouse sem fio v2", 1, BigDecimal.valueOf(79.90))));
        when(orderEventRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        orderService = new OrderService(orderRepository, orderItemRepository, orderEventRepository,
                eventPublisher, catalogStub, paymentStub, transactionTemplate);
    }

    private void reserveOk() {
        when(catalogStubReady.reserveStock(any(ReserveStockRequest.class)))
                .thenReturn(ReserveStockResponse.newBuilder().setReserved(true).setProductId(3).setQuantity(1).build());
    }

    private void charge(String status) {
        when(paymentStubReady.charge(any(ChargeRequest.class)))
                .thenReturn(ChargeResponse.newBuilder()
                        .setPayment(Payment.newBuilder().setId(1).setOrderId(42).setAmount(79.90)
                                .setStatus(status).setIdempotencyKey("order-42").build())
                        .setDeduplicated(false).build());
    }

    private void releaseOk() {
        when(catalogStubReady.releaseStock(any(ReleaseStockRequest.class)))
                .thenReturn(ReleaseStockResponse.newBuilder().setReleased(true).setProductId(3).setQuantity(1).build());
    }

    private void refundOk() {
        when(paymentStubReady.refund(any(RefundRequest.class)))
                .thenReturn(RefundResponse.newBuilder()
                        .setPayment(Payment.newBuilder().setId(1).setOrderId(42).setAmount(79.90)
                                .setStatus("REFUNDED").setIdempotencyKey("order-42").build()).build());
    }

    @Test
    void createFelizPublicaCreatedEConfirmedAposCommit() {
        reserveOk();
        charge("APPROVED");

        OrderService.OrderView view = orderService.create(1L,
                List.of(new ItemView(3L, "Mouse sem fio v2", 1, BigDecimal.valueOf(79.90))));

        assertEquals("CONFIRMED", view.status());

        // ordem garantida: commit do PENDING -> order.created -> commit do
        // CONFIRMED -> order.confirmed (nenhum evento antes do commit).
        InOrder inOrder = inOrder(transactionManager, eventPublisher);
        inOrder.verify(transactionManager).commit(transactionStatus);
        inOrder.verify(eventPublisher).publishCreated(42L, 1L, 79.90);
        inOrder.verify(transactionManager).commit(transactionStatus);
        inOrder.verify(eventPublisher).publishConfirmed(42L, 1L, 79.90);
        verify(eventPublisher, never()).publishCancelled(anyLong(), anyLong(), anyDouble());
    }

    @Test
    void rollbackNaoPublicaFantasma() {
        // falha no meio da transicao do PENDING (2o item): rollback + nenhum evento.
        AtomicInteger saves = new AtomicInteger();
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> {
            if (saves.incrementAndGet() == 2) {
                throw new IllegalStateException("falha simulada no segundo item");
            }
            return invocation.getArgument(0);
        });

        List<ItemView> items = List.of(
                new ItemView(3L, "Mouse sem fio v2", 1, BigDecimal.valueOf(79.90)),
                new ItemView(5L, "Teclado", 1, BigDecimal.valueOf(120.00)));
        assertThrows(IllegalStateException.class, () -> orderService.create(1L, items));

        verify(transactionManager).rollback(transactionStatus);
        verify(eventPublisher, never()).publishCreated(anyLong(), anyLong(), anyDouble());
        verify(eventPublisher, never()).publishConfirmed(anyLong(), anyLong(), anyDouble());
        verify(eventPublisher, never()).publishCancelled(anyLong(), anyLong(), anyDouble());
    }

    @Test
    void sagaComFalhaDeChargeCompensaECancelaPublicandoAposCommit() {
        reserveOk();
        charge("FAILED");
        releaseOk();

        OrderService.OrderView view = orderService.create(1L,
                List.of(new ItemView(3L, "Mouse sem fio v2", 1, BigDecimal.valueOf(79.90))));

        assertEquals("CANCELLED", view.status());
        // compensacao: estoque liberado; sem refund (nao foi cobrado).
        verify(catalogStubReady).releaseStock(any(ReleaseStockRequest.class));
        verify(paymentStubReady, never()).refund(any(RefundRequest.class));

        InOrder inOrder = inOrder(transactionManager, eventPublisher);
        inOrder.verify(transactionManager).commit(transactionStatus);
        inOrder.verify(eventPublisher).publishCreated(42L, 1L, 79.90);
        inOrder.verify(transactionManager).commit(transactionStatus);
        inOrder.verify(eventPublisher).publishCancelled(42L, 1L, 79.90);
        verify(eventPublisher, never()).publishConfirmed(anyLong(), anyLong(), anyDouble());
    }
}
