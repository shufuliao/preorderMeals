package com.example.preordermeals.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "品名不得為空")
    @Column(nullable = false)
    private String name;

    @NotNull(message = "單價不得為空")
    @Min(value = 1, message = "單價必須大於 0")
    @Column(nullable = false)
    private Integer price;

    @NotNull(message = "取餐日不得為空")
    @Column(name = "pickup_date", nullable = false)
    private LocalDate pickupDate;

    @NotNull(message = "下單截止時間不得為空")
    @Column(name = "order_deadline", nullable = false)
    private LocalDateTime orderDeadline;

    @NotNull(message = "總庫存不得為空")
    @Min(value = 0, message = "庫存不可小於 0")
    @Column(nullable = false)
    private Integer stock;

    @Column(name = "per_customer_limit")
    private Integer perCustomerLimit;

    @Version
    private Long version;
}
