package com.example.preordermeals.repository;

import com.example.preordermeals.entity.CustomerProductQuotaLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CustomerProductQuotaLogRepository extends JpaRepository<CustomerProductQuotaLog, Long> {
    List<CustomerProductQuotaLog> findByOrderIdOrderByIdAsc(Long orderId);

    List<CustomerProductQuotaLog> findByCustomerIdAndProductIdOrderByIdDesc(String customerId, Long productId);

    @Query("""
            SELECT COALESCE(SUM(l.quantity), 0)
            FROM CustomerProductQuotaLog l
            WHERE l.customerId = :customerId
            AND l.productId = :productId
            AND l.status IN (0,1,2)
            """)
    Integer sumActiveQuantityByCustomerAndProduct(
            @Param("customerId") String customerId,
            @Param("productId") Long productId
    );
}
