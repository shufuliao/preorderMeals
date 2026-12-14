package com.example.preordermeals.controller;

import com.example.preordermeals.dto.AdminOrderActionRequest;
import com.example.preordermeals.dto.UpdateOrderStatusRequest;
import com.example.preordermeals.entity.CustomerProductQuotaLog;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderService orderService;

    @GetMapping
    public ResponseEntity<Page<Order>> getOrders(
            @RequestParam(value = "customerId", required = false) String customerId,
            @RequestParam(value = "status", required = false) String status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(
                orderService.getAllOrders(
                        normalizeBlankToNull(customerId),
                        normalizeBlankToNull(status),
                        pageable
                )
        );
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Order> updateStatus(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateOrderStatusRequest request
            ) {
        if( request.getStatus() != null) {
            return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus().trim()));
        }
        throw new IllegalArgumentException("狀態不可為空");
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<Order> completeOrder(@PathVariable("id") Long id) {
        return ResponseEntity.ok(orderService.completeOrder(id));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Order> cancelOrder(@PathVariable("id") Long id) {
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }

    @PostMapping("/{id}/mark-paid")
    public ResponseEntity<Order> adminMarkPaid(
            @PathVariable("id") Long id,
            @Valid @RequestBody AdminOrderActionRequest request
    ) {
        return ResponseEntity.ok(orderService.adminMarkPaid(id, request.getReason()));
    }

    @PostMapping("/{id}/admin-cancel")
    public ResponseEntity<Order> adminCancelOrder(
            @PathVariable("id") Long id,
            @Valid @RequestBody AdminOrderActionRequest request
    ) {
        return ResponseEntity.ok(orderService.adminCancelOrder(id, request.getReason()));
    }

    @GetMapping("/{id}/quota-logs")
    public ResponseEntity<List<CustomerProductQuotaLog>> getQuotaLogs(@PathVariable("id") Long id) {
        return ResponseEntity.ok(orderService.getQuotaLogsByOrderId(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    private String normalizeBlankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}