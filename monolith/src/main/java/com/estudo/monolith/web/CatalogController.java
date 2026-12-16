package com.estudo.monolith.web;

import com.estudo.monolith.service.CatalogService;
import com.estudo.monolith.service.CatalogService.ProductView;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Catalogo do monolito: delega ao catalog-service via gRPC (Fase 2 / Task 02).
 */
@RestController
@RequestMapping("/products")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    public record ProductRequest(String name, String description, BigDecimal price, int stock) {
    }

    @GetMapping
    public List<ProductView> list() {
        return catalogService.list();
    }

    @GetMapping("/{id}")
    public ProductView get(@PathVariable long id) {
        return catalogService.get(id);
    }

    @PostMapping
    public ProductView create(@RequestBody ProductRequest request) {
        return catalogService.create(request.name(), request.description(), request.price(), request.stock());
    }

    @PutMapping("/{id}")
    public ProductView update(@PathVariable long id, @RequestBody ProductRequest request) {
        return catalogService.update(id, request.name(), request.description(), request.price(), request.stock());
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable long id) {
        boolean removed = catalogService.delete(id);
        return Map.of("deleted", removed, "id", id);
    }
}