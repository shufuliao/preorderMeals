package com.example.preordermeals.service;

import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.OrderItem;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderExpirationService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void cancelExpiredOrders() {
        LocalDateTime now = LocalDateTime.now();

        List<Order> expiredOrders = orderRepository.findByStatusAndExpiresAtBefore("pending_payment", now);

        if( !expiredOrders.isEmpty()){
            for(Order order : expiredOrders){
                order.setStatus("expired");

                for(OrderItem item : order.getItems()){
                    Product product = item.getProduct();
                    product.setStock(product.getStock() + item.getQuantity());
                    productRepository.save(product);
                }
            }
            orderRepository.saveAll(expiredOrders);
            System.out.println("已自動取消 " + expiredOrders.size() + " 筆過期訂單");
        }
    }
}
