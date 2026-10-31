package com.example.preordermeals.repository;

import com.example.preordermeals.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByStatus(String status);
    List<Order> findByCustomerId(String customerId);
    List<Order> findByCustomerIdAndStatus(String customerId, String status);
}
