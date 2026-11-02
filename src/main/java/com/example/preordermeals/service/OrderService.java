package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.OrderItem;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    @Transactional
    public Order createOrder(CreateOrderRequest request){
        if( request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()){
            Optional<Order> existingOrder = orderRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if(existingOrder.isPresent()){
                return existingOrder.get();
            }
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new RuntimeException("product not found"));

        if (LocalDateTime.now().isAfter(product.getOrderDeadline())){
            throw new IllegalArgumentException("已超過該商品的預購結單時間！");
        }
        if (product.getStock() < request.getQuantity() ||
            product.getPerCustomerLimit() < request.getQuantity()
        ){
            throw new IllegalArgumentException("數量錯誤！");
        }

        product.setStock(product.getStock() - request.getQuantity());
        productRepository.save(product);

        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .status("PENDING")
                .pickupDate(product.getPickupDate())
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .total(product.getPrice() * request.getQuantity())
                .idempotencyKey(request.getIdempotencyKey())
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
                .orElseThrow(() -> new IllegalArgumentException("找不到該筆訂單，ID:" + orderId));
    }

    private static final Set<String> ALLOWED_STATUS = Set.of("PENDING", "PAID", "CANCELLED", "COMPLETED");

    @Transactional
    public Order updateOrderStatus(Long id, String status){
        if (!ALLOWED_STATUS.contains(status)){
            throw new IllegalArgumentException("不合法的訂單狀態: " + status);
        }

        Order order = getOrderById(id);
        order.setStatus(status);
        return orderRepository.save(order);
    }

    public List<Order> getAllOrders(){
        return orderRepository.findAll();
    }

    public Order cancelOrder(Long orderId){
        Order order = getOrderById(orderId);

        if( "CANCELLED".equals(order.getStatus())){
            throw new IllegalStateException("該訂單已經是取消狀態");
        } else if ("COMPLETED".equals(order.getStatus())) {
            throw new IllegalStateException("已完成的訂單無法取消");
        }

        order.setStatus("CANCELLED");

        for(OrderItem item : order.getItems()){
            Product product = item.getProduct();
            product.setStock(product.getStock() + item.getQuantity());
        }

        return orderRepository.save(order);
    }

    public Page<Order> getAllOrders(String customerId, String status, Pageable pageable){
        boolean hasCustomer = customerId != null && !customerId.trim().isEmpty();
        boolean hasStatus = status != null && !status.trim().isEmpty();

        if(hasCustomer && hasStatus){
            return orderRepository.findByCustomerIdAndStatus(customerId, status, pageable);
        }
        else if (hasCustomer) {
            return  orderRepository.findByCustomerId(customerId, pageable);

        } else if (hasStatus) {
            return orderRepository.findByStatus(status, pageable);
            
        }
        return orderRepository.findAll(pageable);
    }
}
