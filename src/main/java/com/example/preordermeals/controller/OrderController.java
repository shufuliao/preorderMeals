package com.example.preordermeals.controller;

import com.example.preordermeals.dto.CreateOrderRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
public class OrderController {
    @PostMapping
    public ResponseEntity<String> createOrder(@RequestBody CreateOrderRequest request) {
        String message = String.format("收到訂單請求！商品 ID: %d, 數量: %d, 客戶: %s",
                request.getProductId(), request.getQuantity(), request.getCustomerId());

        return ResponseEntity.ok(message);
    }
}
