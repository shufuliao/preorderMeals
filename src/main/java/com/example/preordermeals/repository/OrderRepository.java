package com.example.preordermeals.repository;

import com.example.preordermeals.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByStatus(String status, Pageable pageable);
    Page<Order> findByCustomerId(String customerId, Pageable pageable);
    Page<Order> findByCustomerIdAndStatus(String customerId, String status, Pageable pageable);
    List<Order> findByStatusAndExpiresAtBefore(String status, LocalDateTime time);
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    Optional<Order> findByCustomerIdAndIdempotencyKey(String customerId, String idempotencyKey);
}
