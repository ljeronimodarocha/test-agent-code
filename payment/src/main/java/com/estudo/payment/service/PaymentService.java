package com.estudo.payment.service;

import com.estudo.payment.domain.Payment;
import com.estudo.payment.repo.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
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

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    public record ChargeResult(Payment payment, boolean deduplicated) {
    }

    private final PaymentRepository paymentRepository;
    private final TransactionTemplate transactionTemplate;
    private final double failureRate;
    private final long maxDelayMs;

    public PaymentService(PaymentRepository paymentRepository,
                          PlatformTransactionManager transactionManager,
                          @Value("${payment.gateway.failure-rate:0.3}") double failureRate,
                          @Value("${payment.gateway.max-delay-ms:800}") long maxDelayMs) {
        this.paymentRepository = paymentRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.failureRate = failureRate;
        this.maxDelayMs = maxDelayMs;
    }

    /**
     * Charge idempotente (D-003 opcao (a)). Cada tentativa roda em uma
     * transacao propria (TransactionTemplate). Em corrida — duas chamadas
     * concorrentes com a mesma key — o UNIQUE (payments.idempotency_key) barra
     * a duplicata; a segunda tentativa (nova transacao) reencontra a cobranca
     * gravada pela concorrente e a devolve, sem duplicar (Fase 5 / Task 03).
     *
     * Observacao: apos o estouro do UNIQUE, a transacao do PostgreSQL fica
     * "aborted" (comandos ignorados ate o fim do bloco) — por isso a re-leitura
     * da corrida precisa de uma NOVA transacao, nao da mesma sessao poluida.
     */
    public ChargeResult charge(long orderId, BigDecimal amount, String idempotencyKey) {
        try {
            return transactionTemplate.execute(status -> chargeOnce(orderId, amount, idempotencyKey));
        } catch (DataIntegrityViolationException e) {
            log.info("[gateway] corrida na key={} — re lendo em nova transacao (UNIQUE barra a duplicata)",
                    idempotencyKey);
            return transactionTemplate.execute(status -> chargeOnce(orderId, amount, idempotencyKey));
        }
    }

    /** Uma tentativa de cobranca, em transacao propria. */
    private ChargeResult chargeOnce(long orderId, BigDecimal amount, String idempotencyKey) {
        // Idempotencia (D-003 opcao (a)): key ja existente -> devolve sem cobrar de novo.
        var existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            log.info("[gateway] idempotente: key={} ja cobrada (payment {} {})",
                    idempotencyKey, existing.get().getId(), existing.get().getStatus());
            return new ChargeResult(existing.get(), true);
        }

        // Gateway externo simulado: atraso aleatorio + falha aleatoria.
        ThreadLocalRandom random = ThreadLocalRandom.current();
        long delay = random.nextLong(Math.max(1, maxDelayMs));
        sleep(delay);
        boolean approved = random.nextDouble() >= failureRate;
        String status = approved ? "APPROVED" : "FAILED";
        log.info("[gateway] cobranca order={} amount={} delay={}ms -> {} (key={})",
                orderId, amount, delay, status, idempotencyKey);

        Payment payment = paymentRepository.save(new Payment(orderId, amount, status, idempotencyKey));
        return new ChargeResult(payment, false);
    }

    public Payment get(long orderId) {
        return paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalArgumentException("pagamento nao encontrado para o pedido: " + orderId));
    }

    /** Todos os pagamentos, sem filtro (area admin — Fase 9 / task 01). */
    public List<Payment> listAll() {
        return paymentRepository.findAll();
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
        log.info("[gateway] estorno order={} payment={}", orderId, payment.getId());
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