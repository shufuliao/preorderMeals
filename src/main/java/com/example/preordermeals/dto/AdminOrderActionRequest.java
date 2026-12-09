package com.example.preordermeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminOrderActionRequest {
    @NotBlank(message = "管理員操作原因不可為空")
    private String reason;
}
