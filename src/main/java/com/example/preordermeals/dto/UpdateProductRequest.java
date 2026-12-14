package com.example.preordermeals.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class UpdateProductRequest {
    @Pattern(regexp = ".*\\S.*", message = "產品名稱不可為空白")
    private String name;

    @Min(value = 1,message = "單價必須大於 0")
    private Integer price;

    private LocalDate pickupDate;

    private LocalDateTime orderDeadline;

    @Min(value = 0, message = "庫存不可小於 0")
    private Integer stock;

    @Min(value = 1,message = "每人限購數量必須至少為 1")
    private Integer perCustomerLimit;
}
