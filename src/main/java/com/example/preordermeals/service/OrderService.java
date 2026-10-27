package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.OrderItem;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    @Transactional
    public Order createOrder(CreateOrderRequest request){
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new RuntimeException("product not found"));

        if (product.getStock() < request.getQuantity() ||
            product.getPerCustomerLimit() < request.getQuantity()
        ){
            throw new IllegalArgumentException("數量錯誤！");
        }

        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .status("PENDING")
                .pickupDate(product.getPickupDate())
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .total(product.getPrice() * request.getQuantity())
                .build();

        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(request.getQuantity())
                .unitPrice(product.getPrice())
                .lineTotal(product.getPrice() * request.getQuantity())
                .build();

        order.getItems().add(item);

        return orderRepository.save(order);
    }

    public Order getOrderById(Long orderId){
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("找不到該筆訂單，ID:" + orderId));
    }
}
