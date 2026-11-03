package com.example.preordermeals.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CreateOrderRequest {
    @NotEmpty(message = "訂單明細不可為空")
    @Valid
    private List<OrderItemRequest> items;

    private String idempotencyKey;
}