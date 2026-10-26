package com.example.preordermeals.controller;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest request) {
        Order savedOrder = orderService.createOrder(request);

        return ResponseEntity.ok(savedOrder);
    }
}
