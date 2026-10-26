package com.example.preordermeals.service;

import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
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
}
