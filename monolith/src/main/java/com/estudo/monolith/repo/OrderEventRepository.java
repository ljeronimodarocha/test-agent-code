package com.estudo.monolith.repo;

import com.estudo.monolith.domain.OrderEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderEventRepository extends JpaRepository<OrderEvent, Long> {

    List<OrderEvent> findByOrderId(Long orderId);
}