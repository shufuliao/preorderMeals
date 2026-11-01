package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.CreateProductRequest;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;

    public List<Product> getProducts(LocalDate pickupDate) {
        if (pickupDate != null){
            return  productRepository.findByPickupDate(pickupDate);
        }

        return productRepository.findAll();
    }

    public Product createProduct(CreateProductRequest request) {
        Product product = Product.builder()
                .name(request.getName())
                .price(request.getPrice())
                .pickupDate(request.getPickupDate())
                .orderDeadline(request.getOrderDeadline())
                .stock(request.getStock())
                .perCustomerLimit(request.getPerCustomerLimit())
                .build();

        return productRepository.save(product);
    }

}
