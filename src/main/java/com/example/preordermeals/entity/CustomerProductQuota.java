package com.example.preordermeals.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "customer_product_quotas",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"customer_id", "product_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerProductQuota {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "purchased_quantity", nullable = false)
    private Integer purchasedQuantity;
}
