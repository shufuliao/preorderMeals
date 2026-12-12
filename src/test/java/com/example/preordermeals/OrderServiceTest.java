package com.example.preordermeals;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.*;
import com.example.preordermeals.exception.ConflictException;
import com.example.preordermeals.exception.ForbiddenException;
import com.example.preordermeals.repository.CustomerProductQuotaLogRepository;
import com.example.preordermeals.repository.CustomerProductQuotaRepository;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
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
    void updateOrderStatusValidTransitionShouldSucceed() {
        Order order = Order.builder().id(1L).status("pending_payment").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Order updated = orderService.updateOrderStatus(1L, "paid");

        assertEquals("paid", updated.getStatus());
    }

    @Test
    void updateOrderStatusInvalidTransitionShouldThrowIllegalState() {
        Order order = Order.builder().id(1L).status("completed").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class,
                () -> orderService.updateOrderStatus(1L, "paid"));
    }

    @Test
    void completeOrderWhenNotPaidShouldThrowIllegalState() {
        Order order = Order.builder().id(1L).status("pending_payment").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class,
                () -> orderService.completeOrder(1L));
    }

    @Test
    void cancelOrderShouldRestoreProductStock() {
        Product product = Product.builder()
                .id(10L)
                .name("測試餐點")
                .stock(2)
                .build();

        Order order = Order.builder()
                .id(1L)
                .customerId("100")
                .status("pending_payment")
                .build();

        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(3)
                .build();

        order.getItems().add(item);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(productRepository.findByIdWithLock(10L)).thenReturn(Optional.of(product));
        when(quotaRepository.findByCustomerIdAndProductIdWithLock("100", 10L)).thenReturn(Optional.empty());
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Order cancelled = orderService.cancelOrder(1L);

        assertEquals("cancelled", cancelled.getStatus());
        assertEquals(5, product.getStock());
        verify(productRepository).findByIdWithLock(10L);
        verify(quotaRepository).findByCustomerIdAndProductIdWithLock("100", 10L);
        verify(productRepository).save(product);
        verify(orderRepository).save(order);
    }

    @Test
    void cancelCompletedOrderShouldThrowIllegalState() {
        Order order = Order.builder().id(1L).status("completed").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class,
                () -> orderService.cancelOrder(1L));
    }

    @Test
    void createOrderWhenCumulativeQuotaExceededShouldThrowIllegalArgument() {
        Product product = Product.builder()
                .id(10L)
                .name("限量便當")
                .price(120)
                .stock(10)
                .perCustomerLimit(3)
                .pickupDate(java.time.LocalDate.now().plusDays(1))
                .orderDeadline(java.time.LocalDateTime.now().plusHours(2))
                .build();

        CustomerProductQuota existingQuota = CustomerProductQuota.builder()
                .id(1L)
                .customerId("100")
                .productId(10L)
                .purchasedQuantity(2)
                .build();

        OrderItemRequest itemReq = new OrderItemRequest();
        itemReq.setProductId(10L);
        itemReq.setQuantity(2);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(java.util.List.of(itemReq));
        when(productRepository.findByIdWithLock(10L)).thenReturn(Optional.of(product));
        when(quotaRepository.findByCustomerIdAndProductIdWithLock("100", 10L))
                .thenReturn(Optional.of(existingQuota));

        assertThrows(ConflictException.class,
                () -> orderService.createOrder(100L, request));

        assertEquals(10, product.getStock());
        assertEquals(2, existingQuota.getPurchasedQuantity());
    }

    @Test
    void cancelOrderShouldReleaseCustomerQuota() {
        Product product = Product.builder()
                .id(10L)
                .name("限量便當")
                .stock(7)
                .perCustomerLimit(3)
                .build();

        CustomerProductQuota quota = CustomerProductQuota.builder()
                .id(1L)
                .customerId("100")
                .productId(10L)
                .purchasedQuantity(3)
                .build();

        Order order = Order.builder()
                .id(1L)
                .customerId("100")
                .status("pending_payment")
                .build();

        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(2)
                .build();

        order.getItems().add(item);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(productRepository.findByIdWithLock(10L)).thenReturn(Optional.of(product));
        when(quotaRepository.findByCustomerIdAndProductIdWithLock("100", 10L))
                .thenReturn(Optional.of(quota));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(quotaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Order cancelled = orderService.cancelOrder(1L);

        assertEquals("cancelled", cancelled.getStatus());
        assertEquals(9, product.getStock());
        assertEquals(1, quota.getPurchasedQuantity());
        verify(quotaRepository).save(quota);
    }

    @Test
    void expireSingleOrderShouldReleaseStockAndQuotaAndSaveLog() {
        Product product = Product.builder()
                .id(10L)
                .name("測試便當")
                .price(120)
                .stock(5)
                .perCustomerLimit(3)
                .build();

        CustomerProductQuota quota = CustomerProductQuota.builder()
                .customerId("1001")
                .productId(10L)
                .purchasedQuantity(2)
                .build();

        Order order = Order.builder()
                .id(1L)
                .customerId("1001")
                .status("pending_payment")
                .expiresAt(LocalDateTime.now().minusMinutes(5))
                .build();

        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(2)
                .unitPrice(120)
                .lineTotal(240)
                .build();
        order.getItems().add(item);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(productRepository.findByIdWithLock(10L)).thenReturn(Optional.of(product));
        when(quotaRepository.findByCustomerIdAndProductIdWithLock("1001", 10L)).thenReturn(Optional.of(quota));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.expireSingleOrder(1L);

        assertEquals("expired", order.getStatus());
        assertEquals(7, product.getStock()); // 原 5 + 釋放 2
        assertEquals(0, quota.getPurchasedQuantity()); // 原 2 - 扣回 2

        ArgumentCaptor<CustomerProductQuotaLog> logCaptor = ArgumentCaptor.forClass(CustomerProductQuotaLog.class);
        verify(quotaLogRepository).save(logCaptor.capture());

        CustomerProductQuotaLog savedLog = logCaptor.getValue();
        assertEquals(1L, savedLog.getOrderId());
        assertEquals("1001", savedLog.getCustomerId());
        assertEquals(10L, savedLog.getProductId());
        assertEquals(2, savedLog.getQuantity());
        assertEquals(CustomerProductQuotaLog.STATUS_EXPIRED, savedLog.getStatus());
        assertNotNull(savedLog.getResultReason());
    }

    @Test
    void expireOverdueOrdersShouldProcessExpiredOrders() {
        Order expiredOrder = Order.builder()
                .id(2L)
                .customerId("1002")
                .status("pending_payment")
                .expiresAt(LocalDateTime.now().minusMinutes(10))
                .build();

        when(orderRepository.findByStatusAndExpiresAtBefore(eq("pending_payment"), any(LocalDateTime.class)))
                .thenReturn(List.of(expiredOrder));
        when(orderRepository.findById(2L)).thenReturn(Optional.of(expiredOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.expireOverdueOrders();

        assertEquals("expired", expiredOrder.getStatus());
        verify(orderRepository).save(expiredOrder);
    }

    @Test
    void adminMarkPaidShouldUpdateStatusToPaidAndSaveLogWithStatus2() {
        Product product = Product.builder().id(10L).name("測試便當").price(120).build();
        Order order = Order.builder()
                .id(1L)
                .customerId("1001")
                .status("pending_payment")
                .build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(2)
                .unitPrice(120)
                .lineTotal(240)
                .build();
        order.getItems().add(item);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = orderService.adminMarkPaid(1L, "客服核對線下轉帳完成");

        assertEquals("paid", result.getStatus());

        ArgumentCaptor<CustomerProductQuotaLog> logCaptor = ArgumentCaptor.forClass(CustomerProductQuotaLog.class);
        verify(quotaLogRepository).save(logCaptor.capture());

        CustomerProductQuotaLog savedLog = logCaptor.getValue();
        assertEquals(CustomerProductQuotaLog.STATUS_ADMIN_PAID, savedLog.getStatus());
        assertEquals("客服核對線下轉帳完成", savedLog.getResultReason());
    }

    @Test
    void adminCancelOrderShouldReleaseStockAndQuotaAndSaveLogWithStatus5() {
        Product product = Product.builder().id(10L).name("測試便當").stock(4).build();
        CustomerProductQuota quota = CustomerProductQuota.builder()
                .customerId("1001")
                .productId(10L)
                .purchasedQuantity(2)
                .build();
        Order order = Order.builder()
                .id(1L)
                .customerId("1001")
                .status("pending_payment")
                .build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(2)
                .build();
        order.getItems().add(item);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(productRepository.findByIdWithLock(10L)).thenReturn(Optional.of(product));
        when(quotaRepository.findByCustomerIdAndProductIdWithLock("1001", 10L)).thenReturn(Optional.of(quota));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = orderService.adminCancelOrder(1L, "商品缺貨，由 Admin 取消");

        assertEquals("cancelled", result.getStatus());
        assertEquals(6, product.getStock());
        assertEquals(0, quota.getPurchasedQuantity());

        ArgumentCaptor<CustomerProductQuotaLog> logCaptor = ArgumentCaptor.forClass(CustomerProductQuotaLog.class);
        verify(quotaLogRepository).save(logCaptor.capture());

        CustomerProductQuotaLog savedLog = logCaptor.getValue();
        assertEquals(CustomerProductQuotaLog.STATUS_ADMIN_CANCELLED, savedLog.getStatus());
        assertEquals("商品缺貨，由 Admin 取消", savedLog.getResultReason());
    }

    @Test
    void getQuotaLogsByOrderIdShouldReturnOrderedLogs() {
        Order order = Order.builder()
                .id(1L)
                .customerId("1001")
                .status("expired")
                .build();

        CustomerProductQuotaLog pendingLog = CustomerProductQuotaLog.builder()
                .id(1L)
                .orderId(1L)
                .customerId("1001")
                .productId(10L)
                .quantity(2)
                .status(CustomerProductQuotaLog.STATUS_PENDING_PAYMENT)
                .resultReason(null)
                .build();

        CustomerProductQuotaLog expiredLog = CustomerProductQuotaLog.builder()
                .id(2L)
                .orderId(1L)
                .customerId("1001")
                .productId(10L)
                .quantity(2)
                .status(CustomerProductQuotaLog.STATUS_EXPIRED)
                .resultReason("超過付款期限，訂單自動過期失效")
                .build();

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(quotaLogRepository.findByOrderIdOrderByIdAsc(1L))
                .thenReturn(List.of(pendingLog, expiredLog));

        List<CustomerProductQuotaLog> logs = orderService.getQuotaLogsByOrderId(1L);

        assertEquals(2, logs.size());
        assertEquals(CustomerProductQuotaLog.STATUS_PENDING_PAYMENT, logs.get(0).getStatus());
        assertEquals(CustomerProductQuotaLog.STATUS_EXPIRED, logs.get(1).getStatus());
        assertEquals("超過付款期限，訂單自動過期失效", logs.get(1).getResultReason());
        verify(quotaLogRepository).findByOrderIdOrderByIdAsc(1L);
    }

    @Test
    void getOrderByIdForCustomerWhenNotOwnerShouldThrowForbiddenState(){
        Order order = Order.builder()
                .id(1L)
                .customerId("100")
                .status("pending_payment")
                .build();

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        ForbiddenException ex = assertThrows(
                ForbiddenException.class,
                () -> orderService.getOrderByIdForCustomer(1L, 200L)
        );
        assertTrue(ex.getMessage().contains("無權"));
    }

    @Test
    void updateOrderStatusForCustomerToNonCancelledShouldThrowIllegalState(){
        Order order = Order.builder()
                .id(1L)
                .customerId("100")
                .status("pending_payment")
                .build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        assertThrows(
                ConflictException.class,
                () -> orderService.updateOrderStatusForCustomer(1L, "paid", 100L)
        );
        assertEquals("pending_payment", order.getStatus());
    }
}