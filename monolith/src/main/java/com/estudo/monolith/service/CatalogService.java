package com.estudo.monolith.service;

import com.estudo.monolith.domain.Category;
import com.estudo.monolith.domain.Product;
import com.estudo.monolith.domain.Stock;
import com.estudo.monolith.repo.CategoryRepository;
import com.estudo.monolith.repo.ProductRepository;
import com.estudo.monolith.repo.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Catalogo: CRUD de produtos + listagem. Persistencia: products + categories + stock. */
@Service
public class CatalogService {

    private static final String DEFAULT_CATEGORY = "geral";

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final StockRepository stockRepository;

    public CatalogService(ProductRepository productRepository, CategoryRepository categoryRepository,
                          StockRepository stockRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.stockRepository = stockRepository;
    }

    public List<Product> list() {
        List<Product> products = productRepository.findAll();
        products.forEach(p -> p.setStock(stockRepository.findByProductId(p.getId())
                .map(Stock::getQuantity).orElse(0)));
        return products;
    }

    @Transactional
    public Product get(long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("produto nao encontrado: " + id));
        product.setStock(stockRepository.findByProductId(id).map(Stock::getQuantity).orElse(0));
        return product;
    }

    @Transactional
    public Product create(String name, String description, BigDecimal price, int stock) {
        Category category = categoryRepository.findByName(DEFAULT_CATEGORY)
                .orElseGet(() -> categoryRepository.save(new Category(DEFAULT_CATEGORY)));
        Product product = productRepository.save(new Product(name, description, price, category.getId()));
        stockRepository.save(new Stock(product.getId(), stock));
        product.setStock(stock);
        return product;
    }

    @Transactional
    public Product update(long id, String name, String description, BigDecimal price, int stock) {
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("produto nao encontrado: " + id));
        Long categoryId = existing.getCategoryId();
        stockRepository.findByProductId(id).ifPresent(stockRepository::delete);
        productRepository.delete(existing);
        Product updated = productRepository.save(new Product(name, description, price, categoryId));
        stockRepository.save(new Stock(updated.getId(), stock));
        updated.setStock(stock);
        return updated;
    }

    @Transactional
    public boolean delete(long id) {
        if (!productRepository.existsById(id)) {
            return false;
        }
        stockRepository.findByProductId(id).ifPresent(stockRepository::delete);
        productRepository.deleteById(id);
        return true;
    }
}