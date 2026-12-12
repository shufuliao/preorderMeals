package com.example.preordermeals;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.exception.ConflictException;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
public class OrderIntegrationTest {
    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    private Product testProduct;

    @BeforeEach
    void setUp() {
        testProduct = Product.builder()
                .name("測試便當")
                .price(100)
                .stock(10)
                .perCustomerLimit(5)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusDays(1))
                .build();
        testProduct = productRepository.save(testProduct);
    }

    private Order createSampleOrder(int quantity) {
        OrderItemRequest itemReq = new OrderItemRequest();
        itemReq.setProductId(testProduct.getId());
        itemReq.setQuantity(quantity);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(List.of(itemReq));

        return orderService.createOrder(1L, request);
    }

    @Test
    void shouldCreateOrderSuccessfullyAndDeductStock() {
        Order order = createSampleOrder(2);

        assertThat(order).isNotNull();
        assertThat(order.getStatus()).isEqualTo("pending_payment");
        assertThat(order.getTotal()).isEqualTo(200);

        Product updatedProduct = productRepository.findById(testProduct.getId()).orElseThrow();
        assertThat(updatedProduct.getStock()).isEqualTo(8);
    }

    @Test
    void shouldReturnSameOrderWhenIdempotencyKeyIsRepeated() {
        OrderItemRequest itemReq = new OrderItemRequest();
        itemReq.setProductId(testProduct.getId());
        itemReq.setQuantity(1);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(List.of(itemReq));
        request.setIdempotencyKey("test-key-123");

        Order order1 = orderService.createOrder(1L, request);
        Order order2 = orderService.createOrder(1L, request);

        assertThat(order1.getId()).isEqualTo(order2.getId());

        Product updatedProduct = productRepository.findById(testProduct.getId()).orElseThrow();
        assertThat(updatedProduct.getStock()).isEqualTo(9);
    }

    @Test
    void shouldPayOrderSuccessfullyWhenPendingAndNotExpired() {
        Order order = createSampleOrder(2);

        Order paidOrder = orderService.payOrder(order.getId());

        assertThat(paidOrder.getStatus()).isEqualTo("paid");
    }

    @Test
    void shouldRejectPaymentWhenOrderAlreadyPaid() {
        Order order = createSampleOrder(2);
        orderService.payOrder(order.getId());

        assertThatThrownBy(() -> orderService.payOrder(order.getId()))
                .isInstanceOf(ConflictException.class);

        Order latestOrder = orderRepository.findById(order.getId()).orElseThrow();
        assertThat(latestOrder.getStatus()).isEqualTo("paid");
    }

    @Test
    void shouldExpireOrderAndRestoreStockWhenPayingAfterExpiresAt() {
        Order order = createSampleOrder(3); // 初始庫存 10，扣 3 後剩 7
        order.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        orderRepository.saveAndFlush(order);

        assertThatThrownBy(() -> orderService.payOrder(order.getId()))
                .isInstanceOf(ConflictException.class);

        Order latestOrder = orderRepository.findById(order.getId()).orElseThrow();
        Product latestProduct = productRepository.findById(testProduct.getId()).orElseThrow();

        assertThat(latestOrder.getStatus()).isEqualTo("expired");
        assertThat(latestProduct.getStock()).isEqualTo(10);
    }

    @Test
    void shouldRejectCancelWhenOrderAlreadyExpiredAndNotRestoreStockTwice() {
        Order order = createSampleOrder(3); // 扣 3 後剩 7
        order.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        orderRepository.saveAndFlush(order);

        assertThatThrownBy(() -> orderService.payOrder(order.getId()))
                .isInstanceOf(ConflictException.class);
        // 逾時已回補 3，目前庫存應為 10

        assertThatThrownBy(() -> orderService.cancelOrder(order.getId()))
                .isInstanceOf(ConflictException.class);

        Product latestProduct = productRepository.findById(testProduct.getId()).orElseThrow();
        assertThat(latestProduct.getStock()).isEqualTo(10);
    }

    @Test
    void shouldCreateSeparateOrdersWhenDifferentCustomersUseSameIdempotencyKey(){
        OrderItemRequest itemReq1 = new OrderItemRequest();
        itemReq1.setProductId(testProduct.getId());
        itemReq1.setQuantity(1);

        CreateOrderRequest request1 = new CreateOrderRequest();
        request1.setItems(List.of(itemReq1));
        request1.setIdempotencyKey("shared-key-999");

        OrderItemRequest itemReq2 = new OrderItemRequest();
        itemReq2.setProductId(testProduct.getId());
        itemReq2.setQuantity(1);

        CreateOrderRequest request2 = new CreateOrderRequest();
        request2.setItems(List.of(itemReq2));
        request2.setIdempotencyKey("shared-key-999");

        Order orderCustomer1 = orderService.createOrder(1L, request1);
        Order orderCustomer2 = orderService.createOrder(2L, request2);

        assertThat(orderCustomer1.getId()).isNotEqualTo(orderCustomer2.getId());
        assertThat(orderCustomer1.getCustomerId()).isEqualTo("1");
        assertThat(orderCustomer2.getCustomerId()).isEqualTo("2");

        Product updatedProduct = productRepository.findById(testProduct.getId()).orElseThrow();
        assertThat(updatedProduct.getStock()).isEqualTo(8);
    }
}