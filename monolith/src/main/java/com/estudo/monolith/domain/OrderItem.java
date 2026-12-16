package com.estudo.monolith.domain;

import java.math.BigDecimal;

/** Item de um pedido. */
public record OrderItem(long productId, String name, int quantity, BigDecimal unitPrice) {
}