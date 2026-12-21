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
}
