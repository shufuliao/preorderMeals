package com.example.preordermeals.config;

import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    private final ProductRepository productRepository;

    @Override
    public void run(String... args) throws Exception {
        if( productRepository.count() > 0){
            return;
        }

        Product p1 = Product.builder()
                .name("Japanese Bento Box")
                .price(150)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusHours(12))
                .stock(50)
                .perCustomerLimit(2)
                .build();

        Product p2 = Product.builder()
                .name("Double Cheese Pizza")
                .price(280)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusHours(12))
                .stock(20)
                .perCustomerLimit(1)
                .build();

        productRepository.save(p1);
        productRepository.save(p2);

        System.out.println(">> 已成功初始化測試商品資料！");
    }
}
