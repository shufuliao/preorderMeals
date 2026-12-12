package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.CreateProductRequest;
import com.example.preordermeals.dto.UpdateProductRequest;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.exception.BusinessException;
import com.example.preordermeals.exception.ResourceNotFoundException;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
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

    @Transactional
    public Product updateProduct(Long id, UpdateProductRequest request){
        Product product = productRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到商品，ID:" + id));

        if(request.getName() != null){
            if(request.getName().isBlank()){
                throw new BusinessException("INVALID_REQUEST", HttpStatus.BAD_REQUEST,"產品名稱不可為空白");
            }
            product.setName(request.getName().trim());
        }
        if (request.getPrice() != null){
            product.setPrice(request.getPrice());
        }
        if (request.getPickupDate() != null){
            product.setPickupDate(request.getPickupDate());
        }
        if (request.getOrderDeadline() != null){
            product.setOrderDeadline(request.getOrderDeadline());
        }
        if (request.getStock() != null){
            product.setStock(request.getStock());
        }
        if (request.getPerCustomerLimit() != null){
            product.setPerCustomerLimit(request.getPerCustomerLimit());
        }

        return productRepository.save(product);
    }

}
