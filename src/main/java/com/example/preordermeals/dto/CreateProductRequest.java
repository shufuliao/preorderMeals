package com.example.preordermeals.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class CreateProductRequest {
    @NotBlank(message = "產品名稱不可為空")
    private String name;

    @NotNull(message = "價格不可為空")
    @Min(value = 0, message = "價格必須大於或等於 0")
    private Integer price;

    @NotNull(message = "取餐日不可為空")
    private LocalDate pickupDate;

    @NotNull(message = "截單時間不可為空")
    private LocalDateTime orderDeadline;

    @NotNull(message = "庫存不可為空")
    @Min(value = 0, message = "庫存必須大於或等於 0")
    private Integer stock;

    @NotNull(message = "每人限購數量不可為空")
    @Min(value = 1, message = "每人限購數量必須至少為 1")
    private Integer perCustomerLimit;
}
