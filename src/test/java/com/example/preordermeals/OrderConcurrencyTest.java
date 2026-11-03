package com.example.preordermeals;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.OrderService;
import org.apache.catalina.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class OrderConcurrencyTest {
    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    private Product testProduct;

    @BeforeEach
    void setUp(){
        testProduct = Product.builder()
                .name("秒殺限量排骨便當")
                .price(120)
                .stock(5)
                .perCustomerLimit(5)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusDays(1))
                .build();
        testProduct = productRepository.save(testProduct);
    }

    @Test
    void shouldPreventOversellingUnderHighConcurrency() throws InterruptedException {
        int threadCount = 20;
        ExecutorService executorService = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        AtomicInteger sucessCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for(int i = 1; i<=threadCount; i++){
            final long customerId = i;
            executorService.submit(() -> {
                try {
                    OrderItemRequest itemReq = new OrderItemRequest();
                    itemReq.setProductId(testProduct.getId());
                    itemReq.setQuantity(1);

                    CreateOrderRequest request = new CreateOrderRequest();
                    request.setItems(List.of(itemReq));

                    orderService.createOrder(customerId, request);
                    sucessCount.incrementAndGet();
                }
                catch (Exception e){
                    failCount.incrementAndGet();
                }
                finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executorService.shutdown();

        Product finalProduct = productRepository.findById(testProduct.getId()).get();

        System.out.println("=== 搶購測試結果 ===");
        System.out.println("成功搶到單數: " + sucessCount.get());
        System.out.println("失敗/被拒絕單數: " + failCount.get());
        System.out.println("剩餘庫存: " + finalProduct.getStock());

        assertThat(finalProduct.getStock()).isEqualTo(0);
        assertThat(sucessCount.get()).isEqualTo(5);
        assertThat(failCount.get()).isEqualTo(15);
    }
}
