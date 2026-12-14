package com.example.preordermeals.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderItemRequest {
    @NotNull(message = "Product ID 不可為空")
    private Long productId;

    @NotNull
    @Min(value = 1,message = "訂購數量至少要 1 個")
    private Integer quantity;
}
