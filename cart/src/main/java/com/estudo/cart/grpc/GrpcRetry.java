package com.estudo.cart.grpc;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Retry com backoff exponencial (Fase 5 / Task 02, ADR-002) para a chamada
 * gRPC do cart -> catalog (snapshot de produto no AddItem). Regras:
 *
 * - Retenta SOMENTE em UNAVAILABLE (falha de transporte; a chamada nao foi
 *   processada — seguro ate para mutacoes, embora aqui a chamada e leitura).
 * - NAO retenta em DEADLINE_EXCEEDED (o servidor pode ter processado; o
 *   chamador trata — a borda converte em 503).
 * - Backoff exponencial com jitter: 200ms -> 400ms (3 tentativas no total).
 */
public final class GrpcRetry {

    private static final Logger log = LoggerFactory.getLogger(GrpcRetry.class);

    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_DELAY_MS = 200;

    private GrpcRetry() {
    }

    public static <T> T call(String operation, Supplier<T> call) {
        long delay = BASE_DELAY_MS;
        for (int attempt = 1; ; attempt++) {
            try {
                return call.get();
            } catch (StatusRuntimeException e) {
                Status.Code code = e.getStatus().getCode();
                if (code == Status.Code.UNAVAILABLE && attempt < MAX_ATTEMPTS) {
                    log.warn("chamada {} falhou (UNAVAILABLE, tentativa {} de {}); retry em {}ms",
                            operation, attempt, MAX_ATTEMPTS, delay);
                    sleep(delay);
                    delay *= 2;
                } else {
                    if (code == Status.Code.DEADLINE_EXCEEDED) {
                        log.warn("chamada {} estourou o deadline (DEADLINE_EXCEEDED) — sem retry",
                                operation);
                    }
                    throw e;
                }
            }
        }
    }

    private static void sleep(long ms) {
        long jitter = ThreadLocalRandom.current().nextLong(Math.max(1, ms / 2));
        try {
            Thread.sleep(ms + jitter);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("retry interrompido", ie);
        }
    }
}