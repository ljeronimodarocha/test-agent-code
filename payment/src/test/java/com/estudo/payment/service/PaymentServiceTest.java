package com.estudo.payment.service;

import com.estudo.payment.domain.Payment;
import com.estudo.payment.repo.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Teste unitario da idempotencia do payment-service (Fase 11 / task 06).
 * Cobre: key existente devolve a cobranca sem re-cobrar; FAILED e terminal
 * (D-035 — retry com a mesma key devolve o FAILED existente); key nova cobra;
 * corrida no UNIQUE re-le a cobranca da concorrente. Mockito puro (repository +
 * transaction manager mockados), sem contexto Spring nem banco. failure-rate 0.0
 * torna a cobranca deterministica (sempre APPROVED) e max-delay 1ms torna rapida.
 */
class PaymentServiceTest {

    private PaymentRepository repository;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        repository = mock(PaymentRepository.class);
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        service = new PaymentService(repository, txManager, 0.0, 1);
    }

    private Payment payment(String status) {
        return new Payment(1L, new BigDecimal("10.00"), status, "order-1");
    }

    @Test
    void keyExistenteDevolveSemRecobrar() {
        Payment existing = payment("APPROVED");
        when(repository.findByIdempotencyKey("order-1")).thenReturn(Optional.of(existing));

        var result = service.charge(1L, new BigDecimal("10.00"), "order-1");

        assertThat(result.deduplicated()).isTrue();
        assertThat(result.payment()).isSameAs(existing);
        verify(repository, never()).save(any()); // nao re-cobra
    }

    @Test
    void failedTerminalDevolveOFailedExistente() {
        // D-035: FAILED e terminal — um retry com a mesma key devolve o FAILED
        // existente, sem re-cobrar (consistente com a saga que so retenta UNAVAILABLE).
        Payment failed = payment("FAILED");
        when(repository.findByIdempotencyKey("order-1")).thenReturn(Optional.of(failed));

        var result = service.charge(1L, new BigDecimal("10.00"), "order-1");

        assertThat(result.deduplicated()).isTrue();
        assertThat(result.payment().getStatus()).isEqualTo("FAILED");
        verify(repository, never()).save(any()); // nao re-cobra
    }

    @Test
    void keyNovaCobraERetornaNovo() {
        when(repository.findByIdempotencyKey("order-1")).thenReturn(Optional.empty());
        Payment saved = payment("APPROVED");
        when(repository.save(any())).thenReturn(saved);

        var result = service.charge(1L, new BigDecimal("10.00"), "order-1");

        assertThat(result.deduplicated()).isFalse();
        assertThat(result.payment()).isSameAs(saved);
        verify(repository, times(1)).save(any());
    }

    @Test
    void corridaReleituraDevolveCobrancaDaConcorrente() {
        // 1a leitura (fora da transacao): vazio. O save estoura o UNIQUE (corrida
        // com outra chamada da mesma key). A re-leitura devolve a cobranca gravada
        // pela concorrente — sem duplicar (Fase 5 / Task 03).
        when(repository.findByIdempotencyKey("order-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(payment("APPROVED")));
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        var result = service.charge(1L, new BigDecimal("10.00"), "order-1");

        assertThat(result.deduplicated()).isTrue();
        verify(repository, times(1)).save(any()); // apenas a tentativa que estourou
    }
}