package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.OrderItem;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    private static final Set<String> ALLOWED_STATUS = Set.of("pending_payment", "paid", "cancelled", "completed", "expired");

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "pending_payment", Set.of("paid", "cancelled", "expired"),
            "paid", Set.of("completed", "cancelled"),
            "cancelled", Set.of(),
            "completed", Set.of(),
            "expired", Set.of()
    );

    @Transactional
    public Order createOrder(Long customerId, CreateOrderRequest request) {
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<Order> existingOrder = orderRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existingOrder.isPresent()) {
                return existingOrder.get();
            }
        }

        Order order = Order.builder()
                .customerId(String.valueOf(customerId))
                .status("pending_payment")
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        int total = 0;
        java.time.LocalDate earliestPickupDate = null;

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findByIdWithLock(itemReq.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("找不到商品，ID: " + itemReq.getProductId()));

            if (LocalDateTime.now().isAfter(product.getOrderDeadline())) {
                throw new IllegalArgumentException("已超過商品 [" + product.getName() + "] 的預購結單時間！");
            }
            if (product.getStock() < itemReq.getQuantity() ||
                    product.getPerCustomerLimit() < itemReq.getQuantity()) {
                throw new IllegalArgumentException("商品 [" + product.getName() + "] 庫存不足或超過每人限購數量！");
            }

            product.setStock(product.getStock() - itemReq.getQuantity());
            productRepository.save(product);

            int lineTotal = product.getPrice() * itemReq.getQuantity();
            total += lineTotal;

            if (earliestPickupDate == null) {
                earliestPickupDate = product.getPickupDate();
            }

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(product.getPrice())
                    .lineTotal(lineTotal)
                    .build();

            order.getItems().add(orderItem);
        }

        order.setTotal(total);
        order.setPickupDate(earliestPickupDate);

        return orderRepository.save(order);
    }

    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("找不到該筆訂單，ID:" + orderId));
    }

    @Transactional
    public Order updateOrderStatus(Long id, String status) {
        if( !ALLOWED_STATUS.contains(status)) {
            throw new IllegalArgumentException("不合法的訂單狀態: " + status);
        }

        Order order = getOrderById(id);
        return transitionStatus(order, status);
    }

    @Transactional
    public Order completeOrder(Long orderId){
        Order order = getOrderById(orderId);
        return transitionStatus(order, "completed");
    }

    @Transactional
    public Order cancelOrder(Long orderId) {
        Order order = getOrderById(orderId);
        return transitionStatus(order, "cancelled");
    }

    public Page<Order> getAllOrders(String customerId, String status, Pageable pageable) {
        boolean hasCustomer = customerId != null && !customerId.trim().isEmpty();
        boolean hasStatus = status != null && !status.trim().isEmpty();

        if (hasCustomer && hasStatus) {
            return orderRepository.findByCustomerIdAndStatus(customerId, status, pageable);
        } else if (hasCustomer) {
            return orderRepository.findByCustomerId(customerId, pageable);
        } else if (hasStatus) {
            return orderRepository.findByStatus(status, pageable);
        }
        return orderRepository.findAll(pageable);
    }

    @Transactional
    public Order payOrder(Long orderId){
        Order order = getOrderById(orderId);

        if( !"pending_payment".equals(order.getStatus())){
            throw new IllegalStateException("只有待付款（pending_payment）的訂單才能付款，目前狀態: " + order.getStatus());
        }

        if ( LocalDateTime.now().isAfter(order.getExpiresAt())){
            expireOrderInNewTransaction(orderId);
            throw new IllegalStateException("訂單已超過付款期限（expiresAt），已自動轉為已過期（expired）並回補庫存");
        }

        return transitionStatus(order, "paid");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireOrderInNewTransaction(Long orderId){
        Order order = getOrderById(orderId);
        if( "pending_payment".equals(order.getStatus())) {
            transitionStatus(order, "expired");
        }
    }

    private Order transitionStatus(Order order, String targetStatus) {
        String currentStatus = order.getStatus();

        if(currentStatus.equals(targetStatus)) {
            return order;
        }

        Set<String> allowedNext = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if( !allowedNext.contains(targetStatus)) {
            throw new IllegalStateException("不允許的訂單狀態流轉: " + currentStatus + " -> " + targetStatus);
        }

        if( "cancelled".equals(targetStatus) || "expired".equals(targetStatus)){
            restoreStock(order);
        }

        order.setStatus(targetStatus);
        return orderRepository.save(order);
    }

    private void restoreStock(Order order){
        for( OrderItem item : order.getItems()) {
            Product product = productRepository.findByIdWithLock(item.getProduct().getId())
                    .orElseThrow(() -> new IllegalArgumentException("找不到商品，ID: " + item.getProduct().getId()));
            product.setStock(product.getStock() + item.getQuantity());
            productRepository.save(product);
        }
    }
}