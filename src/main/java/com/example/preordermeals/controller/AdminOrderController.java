package com.example.preordermeals.controller;

import com.example.preordermeals.entity.Order;
import com.example.preordermeals.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderService orderService;

    @Value("${app.admin-token:admin-secret}")
    private String expectedAdminToken;

    private void validateAdminToken(String adminToken){
        if( adminToken == null || !expectedAdminToken.equals(adminToken)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "無效或缺少管理員權杖");
        }
    }

    @GetMapping
    public ResponseEntity<List<Order>> getOrders(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @RequestParam(value = "status", required = false) String status
    ) {
        validateAdminToken(adminToken);
        List<Order> orders = ( status == null || status.isBlank())
                ? orderService.getAllOrders()
                : orderService.getAllOrders().stream()
                .filter(order -> status.equals(order.getStatus()))
                .toList();
        return ResponseEntity.ok(orders);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Order> updateStatus(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body
            ) {
        validateAdminToken(adminToken);
        String status = body != null ? body.get("status") : null;
        if( status == null || status.isBlank()){
            throw new IllegalArgumentException("狀態不可為空");
        }

        return ResponseEntity.ok(orderService.updateOrderStatus(id, status.trim()));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<Order> completeOrder(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id
    ) {
        validateAdminToken(adminToken);

        Order completedOrder = orderService.completeOrder(id);
        return ResponseEntity.ok(completedOrder);
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Order> cancelOrder(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id
    ) {
        validateAdminToken(adminToken);
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }
}
