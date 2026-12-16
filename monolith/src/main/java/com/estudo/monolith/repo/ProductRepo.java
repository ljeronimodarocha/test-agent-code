package com.estudo.monolith.repo;

import com.estudo.monolith.domain.Product;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Repositorio em memoria de produtos. */
@Repository
public class ProductRepo {

    private final Map<Long, Product> products = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    public Product save(String name, String description, BigDecimal price, int stock) {
        Product product = new Product(sequence.getAndIncrement(), name, description, price, stock);
        products.put(product.id(), product);
        return product;
    }

    public List<Product> findAll() {
        return List.copyOf(products.values());
    }

    public Optional<Product> findById(long id) {
        return Optional.ofNullable(products.get(id));
    }

    public boolean delete(long id) {
        return products.remove(id) != null;
    }
}