package com.estudo.catalog.service;

import com.estudo.catalog.config.CacheConfig;
import com.estudo.catalog.domain.Category;
import com.estudo.catalog.domain.Product;
import com.estudo.catalog.domain.Stock;
import com.estudo.catalog.repo.CategoryRepository;
import com.estudo.catalog.repo.ProductRepository;
import com.estudo.catalog.repo.StockRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Regras do catalog-service: CRUD + busca paginada + reserva de estoque.
 * Leitura com cache Redis (extra didatico); mutacoes invalidam o cache.
 */
@Service
public class CatalogService {

    private static final String DEFAULT_CATEGORY = "geral";

    public record ProductView(long id, String name, String description,
                              BigDecimal price, String category, int stock) {
    }

    public record PageResult(List<ProductView> products, int page, int pageSize, long total) {
    }

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final StockRepository stockRepository;

    public CatalogService(ProductRepository productRepository, CategoryRepository categoryRepository,
                          StockRepository stockRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.stockRepository = stockRepository;
    }

    /** Listagem paginada com cache Redis. */
    @Cacheable(value = CacheConfig.CACHE_PRODUCTS, keyGenerator = "productListKeyGenerator")
    public PageResult list(int page, int pageSize) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.max(pageSize, 1));
        Page<Product> result = productRepository.findAll(pageable);
        List<ProductView> views = result.getContent().stream().map(this::toView).toList();
        return new PageResult(views, page, pageSize, result.getTotalElements());
    }

    /** Produto unitario com cache Redis. */
    @Cacheable(value = CacheConfig.CACHE_PRODUCTS, key = "#id")
    public ProductView get(long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("produto nao encontrado: " + id));
        return toView(product);
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CACHE_PRODUCTS, allEntries = true)
    public ProductView create(String name, String description, BigDecimal price, String category, int stock) {
        validatePrice(price);
        validateStock(stock);
        String categoryName = (category == null || category.isBlank()) ? DEFAULT_CATEGORY : category;
        Category categoryEntity = categoryRepository.findByName(categoryName)
                .orElseGet(() -> categoryRepository.save(new Category(categoryName)));
        Product product = productRepository.save(new Product(name, description, price, categoryEntity.getId()));
        stockRepository.save(new Stock(product.getId(), stock));
        return toView(product);
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CACHE_PRODUCTS, allEntries = true)
    public ProductView update(long id, String name, String description, BigDecimal price, int stock) {
        validatePrice(price);
        validateStock(stock);
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("produto nao encontrado: " + id));
        existing.setName(name);
        existing.setDescription(description);
        existing.setPrice(price);
        Product saved = productRepository.save(existing);
        Stock stockEntity = stockRepository.findByProductId(id)
                .orElseGet(() -> new Stock(id, stock));
        stockEntity.setQuantity(stock);
        stockRepository.save(stockEntity);
        return toView(saved);
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CACHE_PRODUCTS, allEntries = true)
    public boolean delete(long id) {
        if (!productRepository.existsById(id)) {
            return false;
        }
        stockRepository.findByProductId(id).ifPresent(stockRepository::delete);
        productRepository.deleteById(id);
        return true;
    }

    /**
     * Reserva de estoque ATOMICA (Fase 11 / task 04): um UPDATE condicional
     * (WHERE quantity >= :quantity) em vez de read-modify-write — duas sagas
     * concorrentes nao vendem alem do saldo (elimina o oversell). Rows
     * affected: 1 = reservado; 0 = saldo insuficiente. Produto inexistente
     * continua como IllegalArgumentException (contrato preservado).
     */
    @Transactional
    @CacheEvict(value = CacheConfig.CACHE_PRODUCTS, allEntries = true)
    public boolean reserveStock(long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva: " + quantity);
        }
        stockRepository.findByProductId(productId)
                .orElseThrow(() -> new IllegalArgumentException("estoque inexistente para o produto: " + productId));
        int rows = stockRepository.decrement(productId, quantity);
        return rows == 1;
    }

    /**
     * Liberação de estoque ATOMICA (compensação da saga): UPDATE condicional
     * de incremento (evita lost update em liberacoes concorrentes). Rows
     * affected: 1 = liberado; 0 = estoque do produto nao existe.
     */
    @Transactional
    @CacheEvict(value = CacheConfig.CACHE_PRODUCTS, allEntries = true)
    public boolean releaseStock(long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva: " + quantity);
        }
        stockRepository.findByProductId(productId)
                .orElseThrow(() -> new IllegalArgumentException("estoque inexistente para o produto: " + productId));
        int rows = stockRepository.increment(productId, quantity);
        return rows == 1;
    }

    private void validatePrice(BigDecimal price) {
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("preco deve ser >= 0: " + price);
        }
    }

    private void validateStock(int stock) {
        if (stock < 0) {
            throw new IllegalArgumentException("estoque deve ser >= 0: " + stock);
        }
    }

    private ProductView toView(Product product) {
        String categoryName = categoryRepository.findById(product.getCategoryId())
                .map(Category::getName).orElse("");
        int stockQuantity = stockRepository.findByProductId(product.getId())
                .map(Stock::getQuantity).orElse(0);
        return new ProductView(product.getId(), product.getName(), product.getDescription(),
                product.getPrice(), categoryName, stockQuantity);
    }
}