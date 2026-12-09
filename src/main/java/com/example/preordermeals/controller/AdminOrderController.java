package com.example.preordermeals.controller;

import com.example.preordermeals.dto.AdminOrderActionRequest;
import com.example.preordermeals.entity.CustomerProductQuotaLog;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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

    private void validateAdminToken(String adminToken) {
        if (adminToken == null || !expectedAdminToken.equals(adminToken)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "無效或缺少管理員權杖");
        }
    }

    @GetMapping
    public ResponseEntity<Page<Order>> getOrders(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @RequestParam(value = "customerId", required = false) String customerId,
            @RequestParam(value = "status", required = false) String status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        validateAdminToken(adminToken);
        String normalizedCustomerId = (customerId != null && !customerId.isBlank()) ? customerId.trim() : null;
        String normalizedStatus = (status != null && !status.isBlank()) ? status.trim() : null;
        return ResponseEntity.ok(
                orderService.getAllOrders(normalizedCustomerId, normalizedStatus, pageable)
        );
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Order> updateStatus(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body
    ) {
        validateAdminToken(adminToken);
        String status = body != null ? body.get("status") : null;
        if (status == null || status.isBlank()) {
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

    @PostMapping("/{id}/mark-paid")
    public ResponseEntity<Order> adminMarkPaid(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id,
            @Valid @RequestBody AdminOrderActionRequest request
    ) {
        validateAdminToken(adminToken);
        return ResponseEntity.ok(orderService.adminMarkPaid(id, request.getReason()));
    }

    @PostMapping("/{id}/admin-cancel")
    public ResponseEntity<Order> adminCancelOrder(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id,
            @Valid @RequestBody AdminOrderActionRequest request
    ) {
        validateAdminToken(adminToken);
        return ResponseEntity.ok(orderService.adminCancelOrder(id, request.getReason()));
    }

    @GetMapping("/{id}/quota-logs")
    public ResponseEntity<List<CustomerProductQuotaLog>> getQuotaLogs(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id
    ) {
        validateAdminToken(adminToken);
        return ResponseEntity.ok(orderService.getQuotaLogsByOrderId(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(
            @RequestHeader(value = "X-Admin-Token", required = false) String adminToken,
            @PathVariable("id") Long id
    ) {
        validateAdminToken(adminToken);
        return ResponseEntity.ok(orderService.getOrderById(id));
    }
}