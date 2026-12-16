package com.estudo.monolith.domain;

/** Usuario do monolito (auth). */
public record User(long id, String email, String passwordHash) {
}