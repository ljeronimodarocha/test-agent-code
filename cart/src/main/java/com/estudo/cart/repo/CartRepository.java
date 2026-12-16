package com.estudo.cart.repo;

import com.estudo.cart.domain.Cart;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUserId(Long userId);

    List<Cart> findByUpdatedAtBefore(Instant cutoff);
}