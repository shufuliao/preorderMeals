package com.example.preordermeals.repository;

import com.example.preordermeals.entity.CustomerProductQuota;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomerProductQuotaRepository extends JpaRepository<CustomerProductQuota, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM CustomerProductQuota q WHERE q.customerId = :customerId  AND q.productId = :productId")
    Optional<CustomerProductQuota> findByCustomerIdAndProductIdWithLock(
            @Param("customerId") String customerId,
            @Param("productId") Long productId
    );
}
