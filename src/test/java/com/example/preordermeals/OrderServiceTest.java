package com.example.preordermeals;

import static org.mockito.ArgumentMatchers.any;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.OrderItem;
import com.example.preordermeals.entity.Product;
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
import static org.mockito.Mockito.verify;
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

    @Test
    void cancelOrderShouldRestoreProductStock() {
        Product product = Product.builder()
                .id(10L)
                .name("測試餐點")
                .stock(2)
                .build();

        Order order = Order.builder()
                .id(1L)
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
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Order cancelled = orderService.cancelOrder(1L);

        assertEquals("cancelled", cancelled.getStatus());
        assertEquals(5, product.getStock());
        verify(productRepository).findByIdWithLock(10L);
        verify(productRepository).save(product);
        verify(orderRepository).save(order);
    }

    @Test
    void cancelCompletedOrderShouldThrowIllegalState() {
        Order order = Order.builder().id(1L).status("completed").build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class,
                () -> orderService.cancelOrder(1L));
    }
}
