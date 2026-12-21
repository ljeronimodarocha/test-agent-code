package com.estudo.catalog.service;

import com.estudo.catalog.domain.Stock;
import com.estudo.catalog.repo.CategoryRepository;
import com.estudo.catalog.repo.ProductRepository;
import com.estudo.catalog.repo.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Teste unitario do estoque ATOMICO (Fase 11 / task 04). Cobre:
 * - Concorrencia de reserveStock: estoque 1, duas chamadas simultaneas ->
 *   exatamente UMA reserva passa (sem oversell). O mock do StockRepository
 *   replica a semantica do UPDATE atomico (WHERE quantity >= :q) com um CAS
 *   em AtomicInteger — o caminho do CatalogService (checar existencia ->
 *   decrement -> rows==1) e o codigo real de producao.
 * - Concorrencia de releaseStock: duas liberacoes simultaneas -> ambas passam
 *   e o saldo final e a soma (sem lost update do read-modify-write).
 * - Validacoes de entrada: preco/estoque negativos em create/update.
 *
 * Padrao do repositorio: JUnit puro + Mockito (familia dos testes de contrato
 * e do OrderServicePostCommitTest). Sem banco real — a atomicidade do SQL
 * e verificada pela simulacao fiel do primitive (CAS atomico).
 */
class CatalogStockAtomicTest {

    private StockRepository stockRepository;
    private CategoryRepository categoryRepository;
    private ProductRepository productRepository;
    private CatalogService catalogService;

    /** Saldo simulado do produto 1 (estoque inicial configuravel). */
    private AtomicInteger simulatedStock;

    @BeforeEach
    void setUp() {
        stockRepository = mock(StockRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        productRepository = mock(ProductRepository.class);
        simulatedStock = new AtomicInteger(1);
        when(stockRepository.findByProductId(1L))
                .thenReturn(Optional.of(new Stock(1L, simulatedStock.get())));

        // replica fiel do UPDATE atomico do StockRepository.decrement:
        // "update stock set quantity = quantity - :q where product_id = :p and quantity >= :q"
        // rows affected: 1 se decrementou; 0 se saldo insuficiente. CAS atomico.
        // O resultado e regravado a cada tentativa do CAS (updateAndGet reexecuta
        // o lambda quando o CAS falha) — sem isso, uma tentativa falhada que ja
        // marcou "reservado" contaminaria a reexecucao.
        when(stockRepository.decrement(anyLong(), ArgumentMatchers.anyInt())).thenAnswer(invocation -> {
            int q = invocation.getArgument(1);
            AtomicInteger rows = new AtomicInteger(0);
            simulatedStock.updateAndGet(cur -> {
                if (cur >= q) {
                    rows.set(1);
                    return cur - q;
                }
                rows.set(0);
                return cur;
            });
            return rows.get();
        });

        // replica do UPDATE atomico de incremento (releaseStock): sem lost update.
        when(stockRepository.increment(anyLong(), ArgumentMatchers.anyInt())).thenAnswer(invocation -> {
            int q = invocation.getArgument(1);
            simulatedStock.updateAndGet(cur -> cur + q);
            return 1;
        });

        catalogService = new CatalogService(productRepository, categoryRepository, stockRepository);
    }

    @Test
    void duasReservasConcorrentesComEstoqueUmSoUmaPassa() throws Exception {
        int threads = 2;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicBoolean results[] = new AtomicBoolean[threads];
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            results[idx] = new AtomicBoolean(false);
            new Thread(() -> {
                try {
                    start.await();
                    results[idx].set(catalogService.reserveStock(1L, 1));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        assertTrue(done.await(10, java.util.concurrent.TimeUnit.SECONDS), "threads nao concluíram");

        long successes = 0;
        for (AtomicBoolean r : results) {
            if (r.get()) {
                successes++;
            }
        }
        assertEquals(1, successes, "com estoque 1, exatamente uma reserva deve passar (sem oversell)");
        assertEquals(0, simulatedStock.get(), "saldo final deve ser 0");
    }

    @Test
    void duasLiberacoesConcorrentesNaoPerdemAtualizacao() throws Exception {
        simulatedStock.set(0);
        int threads = 2;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicBoolean results[] = new AtomicBoolean[threads];
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            results[idx] = new AtomicBoolean(false);
            new Thread(() -> {
                try {
                    start.await();
                    results[idx].set(catalogService.releaseStock(1L, 1));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        assertTrue(done.await(10, java.util.concurrent.TimeUnit.SECONDS), "threads nao concluíram");

        for (AtomicBoolean r : results) {
            assertTrue(r.get(), "ambas as liberacoes devem passar");
        }
        assertEquals(2, simulatedStock.get(), "saldo final deve ser 2 (sem lost update)");
    }

    @Test
    void createComEstoqueNegativoLanca() {
        assertThrows(IllegalArgumentException.class,
                () -> catalogService.create("Mouse", "desc", BigDecimal.valueOf(79.90), "geral", -5));
    }

    @Test
    void updateComPrecoNegativoLanca() {
        assertThrows(IllegalArgumentException.class,
                () -> catalogService.update(1L, "Mouse", "desc", BigDecimal.valueOf(-1.00), 10));
    }
}
