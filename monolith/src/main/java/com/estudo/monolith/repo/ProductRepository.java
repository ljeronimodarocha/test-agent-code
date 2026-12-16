package com.estudo.monolith.repo;

import com.estudo.monolith.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}