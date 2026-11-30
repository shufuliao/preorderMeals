package com.example.preordermeals.controller;

import com.example.preordermeals.entity.Order;
import com.example.preordermeals.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderService orderService;

    @Value("${app.admin-token:admin-secret}")
    private String expectedAdminToken;

    @PostMapping("/{id}/complete")
    public ResponseEntity<Order> completeOrder(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id
    ) {
        if( adminToken == null || !expectedAdminToken.equals(adminToken)){
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "無效或缺少管理員權杖");
        }

        Order completedOrder = orderService.completeOrder(id);
        return ResponseEntity.ok(completedOrder);
    }
}
