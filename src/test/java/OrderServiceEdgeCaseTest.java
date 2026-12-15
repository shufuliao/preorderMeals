package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.exception.BusinessException;
import com.example.preordermeals.exception.ConflictException;
import com.example.preordermeals.exception.ForbiddenException;
import com.example.preordermeals.repository.CustomerProductQuotaLogRepository;
import com.example.preordermeals.repository.CustomerProductQuotaRepository;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceEdgeCaseTest {

    @Mock private OrderRepository orderRepository;
    @Mock private ProductRepository productRepository;
    @Mock private CustomerProductQuotaRepository quotaRepository;
    @Mock private CustomerProductQuotaLogRepository quotaLogRepository;

    @InjectMocks
    private OrderService orderService;

    @Test
    void createOrder_whenCustomerIdIsNull_shouldThrowForbiddenException() {
        CreateOrderRequest req = new CreateOrderRequest();

        assertThrows(ForbiddenException.class, () -> orderService.createOrder(null, req));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void adminMarkPaid_whenReasonIsBlank_shouldThrowBusinessException() {
        assertThrows(BusinessException.class, () -> orderService.adminMarkPaid(1L, "   "));
        verify(orderRepository, never()).findById(any());
    }

    @Test
    void adminCancelOrder_whenReasonIsNull_shouldThrowBusinessException() {
        assertThrows(BusinessException.class, () -> orderService.adminCancelOrder(1L, null));
        verify(orderRepository, never()).findById(any());
    }

    @Test
    void updateOrderStatus_fromCompletedToCancelled_shouldThrowConflictException() {
        Order completedOrder = Order.builder()
                .id(10L)
                .customerId("1")
                .status("completed")
                .build();
        when(orderRepository.findById(10L)).thenReturn(Optional.of(completedOrder));

        assertThrows(ConflictException.class, () -> orderService.updateOrderStatus(10L, "cancelled"));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void payOrder_whenAlreadyExpired_shouldThrowOrderExpiredConflict() {
        Order expiredOrder = Order.builder()
                .id(20L)
                .customerId("1")
                .status("pending_payment")
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .build();
        when(orderRepository.findById(20L)).thenReturn(Optional.of(expiredOrder));

        ConflictException ex = assertThrows(ConflictException.class, () -> orderService.payOrder(20L));
        assertEquals("ORDER_EXPIRED", ex.getCode());
    }
}