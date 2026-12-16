package com.estudo.monolith.service;

import com.estudo.monolith.domain.Product;
import com.estudo.monolith.repo.ProductRepo;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/** Catalogo: CRUD + listagem de produtos. */
@Service
public class CatalogService {

    private final ProductRepo productRepo;

    public CatalogService(ProductRepo productRepo) {
        this.productRepo = productRepo;
    }

    public List<Product> list() {
        return productRepo.findAll();
    }

    public Product get(long id) {
        return productRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("produto nao encontrado: " + id));
    }

    public Product create(String name, String description, BigDecimal price, int stock) {
        return productRepo.save(name, description, price, stock);
    }

    public Product update(long id, String name, String description, BigDecimal price, int stock) {
        Product existing = get(id);
        Product updated = productRepo.save(name, description, price, stock);
        // repositorio em memoria: id muda; mantem simples (substituicao)
        productRepo.delete(existing.id());
        return updated;
    }

    public boolean delete(long id) {
        return productRepo.delete(id);
    }
}