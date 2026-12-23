package com.twiggy.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, String> {

    Optional<Order> findByIdAndUserId(String id, Long userId);

    Optional<Order> findByConfirmationId(String confirmationId);

    List<Order> findTop10ByUserIdOrderByPlacedAtDesc(Long userId);
}
