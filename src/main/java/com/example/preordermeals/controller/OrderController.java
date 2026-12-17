package com.example.preordermeals.controller;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<Order> createOrder(
            HttpServletRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest createOrderRequest
    ) {
        if ((createOrderRequest.getIdempotencyKey() == null || createOrderRequest.getIdempotencyKey().isBlank())
                && idempotencyKey != null && !idempotencyKey.isBlank()) {
            createOrderRequest.setIdempotencyKey(idempotencyKey.trim());
        }

        Long customerId = currentCustomerId(request);
        Order savedOrder = orderService.createOrder(customerId, createOrderRequest);
        return ResponseEntity.ok(savedOrder);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrderById(
            HttpServletRequest request,
            @PathVariable Long orderId
    ) {
        Long customerId = currentCustomerId(request);
        Order order = orderService.getOrderByIdForCustomer(orderId, customerId);
        return ResponseEntity.ok(order);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Order> updateOrderStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestParam String status
    ) {
        Long customerId = currentCustomerId(request);
        status = (status != null) ? status.trim() : null;
        Order updatedOrder = orderService.updateOrderStatusForCustomer(id, status, customerId);
        return ResponseEntity.ok(updatedOrder);
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Order> cancelOrder(
            HttpServletRequest request,
            @PathVariable("id") Long id
    ) {
        Long customerId = currentCustomerId(request);
        Order canceledOrder = orderService.cancelOrderForCustomer(id, customerId);
        return ResponseEntity.ok(canceledOrder);
    }

    @GetMapping
    public ResponseEntity<Page<Order>> getOrders(
            HttpServletRequest request,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String status,
            Pageable pageable
    ) {
        Long currentCustomerId = currentCustomerId(request);
        String effectiveCustomerId = (currentCustomerId != null) ? String.valueOf(currentCustomerId) : customerId;
        Page<Order> orders = orderService.getAllOrders(effectiveCustomerId, status, pageable);
        return ResponseEntity.ok(orders);
    }

    private Long currentCustomerId(HttpServletRequest request){
        return (Long) request.getAttribute("currentCustomerId");
    }
}