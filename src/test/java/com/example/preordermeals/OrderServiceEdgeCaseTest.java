package com.example.preordermeals;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.exception.BusinessException;
import com.example.preordermeals.exception.ConflictException;
import com.example.preordermeals.exception.ForbiddenException;
import com.example.preordermeals.repository.CustomerProductQuotaLogRepository;
import com.example.preordermeals.repository.CustomerProductQuotaRepository;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.OrderService;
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

    @Test
    void createOrder_whenIdempotencyKeyAlreadyExists_shouldReturnExistingOrderWithoutLockingProduct(){
        Order existing = Order.builder()
                .id(99L)
                .customerId("7")
                .status("pending_payment")
                .build();

        CreateOrderRequest req = new CreateOrderRequest();
        req.setIdempotencyKey("  idem-key-1  ");

        when(orderRepository.findByCustomerIdAndIdempotencyKey("7", "idem-key-1"))
                .thenReturn(Optional.of(existing));

        Order result = orderService.createOrder(7L, req);

        assertEquals(99L, result.getId());
        verify(productRepository, never()).findByIdWithLock(any());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void payOrderForCustomer_whenNotOwner_shouldThrowForbiddenException(){
        Order order = Order.builder()
                .id(30L)
                .customerId("1")
                .status("pending_payment")
                .build();

        when(orderRepository.findById(30L)).thenReturn(Optional.of(order));

        assertThrows(ForbiddenException.class, () -> orderService.payOrderForCustomer(30L, 2L));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void payOrder_whenAlreadyPaid_shouldThrowInvalidStateTransitionConflict(){
        Order paidOrder = Order.builder()
                .id(40L)
                .customerId("1")
                .status("paid")
                .build();
        when(orderRepository.findById(40L)).thenReturn(Optional.of(paidOrder));

        ConflictException ex = assertThrows(ConflictException.class, () -> orderService.payOrder(40L));
        assertEquals("INVALID_STATE_TRANSITION", ex.getCode());
    }

    @Test
    void updateOrderStatus_whenStatusNotAllowed_shouldThrowInvalidRequestBusinessException(){
        BusinessException ex = assertThrows(BusinessException.class, () -> orderService.updateOrderStatus(1L, "shipped"));
        assertEquals("INVALID_REQUEST", ex.getCode());
        verify(orderRepository, never()).findById(any());
    }
}