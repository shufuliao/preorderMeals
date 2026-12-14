package com.example.preordermeals.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "customer_product_quota_logs",
        indexes = {
                @Index(name = "idx_quota_log_order_id", columnList = "order_id"),
                @Index(name = "idx_quota_log_customer_product", columnList = "customer_id, product_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerProductQuotaLog {
    public static final short STATUS_PENDING_PAYMENT = 0;
    public static final short STATUS_PAID = 1;
    public static final short STATUS_ADMIN_PAID = 2;
    public static final short STATUS_EXPIRED = 3;
    public static final short STATUS_USER_CANCELLED = 4;
    public static final short STATUS_ADMIN_CANCELLED = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    private Short status;

    @Column(name = "result_reason", length = 255)
    private String resultReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if(this.createdAt == null){
            this.createdAt = LocalDateTime.now();
        }
        if( java.util.Objects.equals(this.status, STATUS_PENDING_PAYMENT)) {
            this.resultReason = null;
        }
    }
}
