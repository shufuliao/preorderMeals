package com.example.preordermeals;

import static org.mockito.ArgumentMatchers.any;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.hamcrest.Matchers.any;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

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

        assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus(1L, "paid"));
    }

    @Test
    void completeOrderWhenNotPaidShouldThrowIllegalState() {
        Order order = Order.builder().id(1L).status("pending_payment").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class,
                () -> orderService.completeOrder(1L));
    }
}
