package com.estudo.payment.service;

import com.estudo.payment.domain.Payment;
import com.estudo.payment.repo.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Regras do payment-service (ADR-007 + D-003 opcao (a)):
 * - Charge idempotente: idempotency_key unica; retry com a mesma key devolve
 *   a cobranca existente (nao duplica).
 * - Gateway externo SIMULADO com atraso/falha aleatorios (insumo para a Fase 5:
 *   deadline/retry/timeout do gRPC).
 * - Refund: estorno de cobranca aprovada (acionado no cancelamento da saga).
 */
@Service
public class PaymentService {

    public record ChargeResult(Payment payment, boolean deduplicated) {
    }

    private final PaymentRepository paymentRepository;
    private final double failureRate;
    private final long maxDelayMs;

    public PaymentService(PaymentRepository paymentRepository,
                          @Value("${payment.gateway.failure-rate:0.3}") double failureRate,
                          @Value("${payment.gateway.max-delay-ms:800}") long maxDelayMs) {
        this.paymentRepository = paymentRepository;
        this.failureRate = failureRate;
        this.maxDelayMs = maxDelayMs;
    }

    @Transactional
    public ChargeResult charge(long orderId, BigDecimal amount, String idempotencyKey) {
        // Idempotencia (D-003 opcao (a)): key ja existente -> devolve sem cobrar de novo.
        var existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            System.out.println("[gateway] idempotente: key=" + idempotencyKey
                    + " ja cobrada (payment " + existing.get().getId() + " " + existing.get().getStatus() + ")");
            return new ChargeResult(existing.get(), true);
        }

        // Gateway externo simulado: atraso aleatorio + falha aleatoria.
        ThreadLocalRandom random = ThreadLocalRandom.current();
        long delay = random.nextLong(Math.max(1, maxDelayMs));
        sleep(delay);
        boolean approved = random.nextDouble() >= failureRate;
        String status = approved ? "APPROVED" : "FAILED";
        System.out.println("[gateway] cobranca order=" + orderId + " amount=" + amount
                + " delay=" + delay + "ms -> " + status + " (key=" + idempotencyKey + ")");

        Payment payment = paymentRepository.save(new Payment(orderId, amount, status, idempotencyKey));
        return new ChargeResult(payment, false);
    }

    public Payment get(long orderId) {
        return paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalArgumentException("pagamento nao encontrado para o pedido: " + orderId));
    }

    /** Estorno: apenas de cobranca aprovada (usado no cancelamento da saga/task 04). */
    @Transactional
    public Payment refund(long orderId) {
        Payment payment = get(orderId);
        if (!"APPROVED".equals(payment.getStatus())) {
            throw new IllegalStateException("pagamento " + payment.getId() + " esta em "
                    + payment.getStatus() + " (so se estorna APPROVED)");
        }
        payment.setStatus("REFUNDED");
        paymentRepository.save(payment);
        System.out.println("[gateway] estorno order=" + orderId + " payment=" + payment.getId());
        return payment;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}