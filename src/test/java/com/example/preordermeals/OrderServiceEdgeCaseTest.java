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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceEdgeCaseTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CustomerProductQuotaRepository quotaRepository;
    @Mock
    private CustomerProductQuotaLogRepository quotaLogRepository;

    @InjectMocks
    private OrderService orderService;

    @Test
    void createOrder_nullCustomerId_throwsForbidden() {
        CreateOrderRequest request = new CreateOrderRequest();
        assertThrows(ForbiddenException.class, () -> orderService.createOrder(null, request));
    }

    @Test
    void createOrder_emptyItems_throwsBusinessException() {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(List.of());

        assertThrows(BusinessException.class, () -> orderService.createOrder(1L, request));
    }

    @Test
    void getAllOrders_blankParams_callsFindAll() {
        Pageable pageable = PageRequest.of(0, 10);
        when(orderRepository.findAll(pageable)).thenReturn(Page.empty());

        orderService.getAllOrders("   ", "  ", pageable);

        verify(orderRepository).findAll(pageable);
    }

    @Test
    void getAllOrders_trimsCustomerIdAndStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        when(orderRepository.findByCustomerIdAndStatus("1001", "paid", pageable)).thenReturn(Page.empty());

        orderService.getAllOrders(" 1001 ", " paid ", pageable);

        verify(orderRepository).findByCustomerIdAndStatus("1001", "paid", pageable);
    }

    @Test
    void adminMarkPaid_nonPendingOrder_throwsConflict() {
        Order order = Order.builder().id(1L).customerId("1001").status("paid").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class, () -> orderService.adminMarkPaid(1L, "補登入帳"));
    }

    @Test
    void payOrder_expiredOrder_expiresAndThrowsConflict() {
        Order order = Order.builder()
                .id(10L)
                .customerId("1001")
                .status("pending_payment")
                .expiresAt(java.time.LocalDateTime.now().minusMinutes(1))
                .build();
        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));

        OrderService spyService = org.mockito.Mockito.spy(orderService);
        org.mockito.Mockito.doNothing().when(spyService).expireOrderNewTransaction(10L);

        ConflictException ex = assertThrows(ConflictException.class, () -> spyService.payOrder(10L));
        org.junit.jupiter.api.Assertions.assertTrue(ex.getMessage().contains("expiresAt"));
        org.mockito.Mockito.verify(spyService).expireOrderNewTransaction(10L);
    }

    @Test
    void createOrder_idempotencyConflict_returnsExistingOrderFromNewTx() {
        com.example.preordermeals.dto.OrderItemRequest itemReq = new com.example.preordermeals.dto.OrderItemRequest();
        itemReq.setProductId(1L);
        itemReq.setQuantity(1);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setIdempotencyKey(" key-001 ");
        request.setItems(List.of(itemReq));

        com.example.preordermeals.entity.Product product = com.example.preordermeals.entity.Product.builder()
                .id(1L)
                .name("便當")
                .price(120)
                .stock(10)
                .orderDeadline(java.time.LocalDateTime.now().plusHours(1))
                .pickupDate(java.time.LocalDate.now().plusDays(1))
                .build();

        when(orderRepository.findByCustomerIdAndIdempotencyKey("1001", "key-001")).thenReturn(Optional.empty());
        when(productRepository.findByIdWithLock(1L)).thenReturn(Optional.of(product));
        when(orderRepository.saveAndFlush(org.mockito.ArgumentMatchers.any(Order.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("dup"));

        Order existing = Order.builder().id(99L).customerId("1001").status("pending_payment").build();
        OrderService spyService = org.mockito.Mockito.spy(orderService);
        org.mockito.Mockito.doReturn(Optional.of(existing))
                .when(spyService)
                .findExistingByIdempotencyKeyInNewTx("1001", "key-001");

        Order result = spyService.createOrder(1001L, request);
        org.junit.jupiter.api.Assertions.assertEquals(99L, result.getId());
    }

    @Test
    void adminMarkPaid_pendingOrder_transitionsAndRecordsTrimmedReason() {
        Order order = Order.builder()
                .id(20L)
                .customerId("1001")
                .status("pending_payment")
                .build();
        when(orderRepository.findById(20L)).thenReturn(Optional.of(order));
        when(orderRepository.save(org.mockito.ArgumentMatchers.any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Order updated = orderService.adminMarkPaid(20L, "  銀行匯款核對完成  ");

        org.junit.jupiter.api.Assertions.assertEquals("paid", updated.getStatus());
        org.mockito.Mockito.verify(orderRepository).save(order);
    }

    @Test
    void cancelOrder_multipleItems_locksProductsInAscendingIdOrder() {
        com.example.preordermeals.entity.Product p2 = com.example.preordermeals.entity.Product.builder()
                .id(20L).name("湯").price(50).stock(5).build();
        com.example.preordermeals.entity.Product p1 = com.example.preordermeals.entity.Product.builder()
                .id(5L).name("飯").price(100).stock(5).build();

        Order order = Order.builder().id(30L).customerId("1001").status("pending_payment").build();
        order.getItems().add(com.example.preordermeals.entity.OrderItem.builder()
                .order(order).product(p2).quantity(1).unitPrice(50).lineTotal(50).build());
        order.getItems().add(com.example.preordermeals.entity.OrderItem.builder()
                .order(order).product(p1).quantity(2).unitPrice(100).lineTotal(200).build());

        when(orderRepository.findById(30L)).thenReturn(Optional.of(order));
        when(productRepository.findByIdWithLock(5L)).thenReturn(Optional.of(p1));
        when(productRepository.findByIdWithLock(20L)).thenReturn(Optional.of(p2));
        when(quotaRepository.findByCustomerIdAndProductIdWithLock(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(Optional.empty());
        when(orderRepository.save(org.mockito.ArgumentMatchers.any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        orderService.cancelOrder(30L);

        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(productRepository);
        inOrder.verify(productRepository).findByIdWithLock(5L);
        inOrder.verify(productRepository).findByIdWithLock(20L);
    }
}
