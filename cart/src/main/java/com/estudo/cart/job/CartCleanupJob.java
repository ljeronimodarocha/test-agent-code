package com.estudo.cart.job;

import com.estudo.cart.service.CartService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cleanup de carrinhos abandonados (extra didatico da Fase 3 / Task 01).
 * Roda a cada minuto e remove carts inativos ha mais do que cart.cleanup.ttl-minutes.
 */
@Component
@EnableScheduling
public class CartCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(CartCleanupJob.class);

    private final CartService cartService;
    private final int ttlMinutes;

    public CartCleanupJob(CartService cartService,
                          @Value("${cart.cleanup.ttl-minutes:30}") int ttlMinutes) {
        this.cartService = cartService;
        this.ttlMinutes = ttlMinutes;
    }

    @Scheduled(fixedRate = 60_000)
    public void cleanup() {
        int removed = cartService.cleanupAbandoned(ttlMinutes);
        if (removed > 0) {
            log.info("[cart-cleanup] carrinhos abandonados removidos: {}", removed);
        }
    }
}