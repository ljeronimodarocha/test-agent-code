package com.estudo.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Esqueleto do catalog-service (Fase 0). O CRUD de produtos/categorias,
 * busca, reserva de estoque e cache Redis chegam nas fases seguintes.
 */
@SpringBootApplication
public class CatalogApplication {
    public static void main(String[] args) {
        SpringApplication.run(CatalogApplication.class, args);
    }
}