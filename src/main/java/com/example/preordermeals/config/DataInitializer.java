package com.example.preordermeals.config;

import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Profile("!prod")
@Slf4j
public class DataInitializer implements CommandLineRunner {
    private final ProductRepository productRepository;

    @Override
    public void run(String... args) throws Exception {
        if( productRepository.count() > 0){
            return;
        }

        Product p1 = Product.builder()
                .name("日式便當")
                .price(150)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusHours(12))
                .stock(50)
                .perCustomerLimit(2)
                .build();

        Product p2 = Product.builder()
                .name("雙層起司披薩")
                .price(280)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusHours(12))
                .stock(20)
                .perCustomerLimit(1)
                .build();

        productRepository.saveAll(List.of(p1, p2));

        log.info(">> 已成功初始化測試商品資料！");
    }
}
