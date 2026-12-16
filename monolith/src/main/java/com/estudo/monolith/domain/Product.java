package com.estudo.monolith.domain;

import java.math.BigDecimal;

/** Produto do catalogo. */
public record Product(long id, String name, String description, BigDecimal price, int stock) {
}