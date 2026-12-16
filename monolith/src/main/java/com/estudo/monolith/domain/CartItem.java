package com.estudo.monolith.domain;

import java.math.BigDecimal;

/** Item do carrinho. */
public record CartItem(long productId, String name, int quantity, BigDecimal unitPrice) {
}