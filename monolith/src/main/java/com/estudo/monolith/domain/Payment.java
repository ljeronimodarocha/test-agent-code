package com.estudo.monolith.domain;

import java.math.BigDecimal;

/** Cobranca simulada do payment. */
public record Payment(long orderId, BigDecimal amount, String status) {
}