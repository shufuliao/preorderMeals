package com.example.preordermeals.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateOrderRequest {
    @NotNull(message = "Product ID 不可為空")
    private Long productId;

    @Min(value = 1, message = "訂購數量至少要 1 個")
    private Integer quantity;

    @NotNull(message = "Customer ID 不可為空")
    private String customerId;

    private String idempotencyKey;
}
