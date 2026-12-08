package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.*;
import com.example.preordermeals.repository.CustomerProductQuotaLogRepository;
import com.example.preordermeals.repository.CustomerProductQuotaRepository;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CustomerProductQuotaRepository quotaRepository;
    private final CustomerProductQuotaLogRepository quotaLogRepository;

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

        String customerIdStr = String.valueOf(customerId);

        Order order = Order.builder()
                .customerId(customerIdStr)
                .status("pending_payment")
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        int total = 0;
        LocalDate earliestPickupDate = null;

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findByIdWithLock(itemReq.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("找不到商品，ID: " + itemReq.getProductId()));

            if (LocalDateTime.now().isAfter(product.getOrderDeadline())) {
                throw new IllegalArgumentException("已超過商品 [" + product.getName() + "] 的預購結單時間！");
            }
            if (product.getStock() < itemReq.getQuantity()) {
                throw new IllegalArgumentException("商品 [" + product.getName() + "] 庫存不足！");
            }

            CustomerProductQuota quota = null;
            if (product.getPerCustomerLimit() != null) {
                quota = quotaRepository.findByCustomerIdAndProductIdWithLock(customerIdStr, product.getId())
                        .orElseGet(() -> CustomerProductQuota.builder()
                                .customerId(customerIdStr)
                                .productId(product.getId())
                                .purchasedQuantity(0)
                                .build());

                int nextPurchasedQty = quota.getPurchasedQuantity() + itemReq.getQuantity();
                if (nextPurchasedQty > product.getPerCustomerLimit()) {
                    throw new IllegalArgumentException(
                            "商品 [" + product.getName() + "] 超過每人累計限購數量（已購 "
                                    + quota.getPurchasedQuantity() + "，限購 " + product.getPerCustomerLimit() + "）！"
                    );
                }
            }

            product.setStock(product.getStock() - itemReq.getQuantity());
            productRepository.save(product);

            if (quota != null) {
                quota.setPurchasedQuantity(quota.getPurchasedQuantity() + itemReq.getQuantity());
                quotaRepository.save(quota);
            }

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
        if (!ALLOWED_STATUS.contains(status)) {
            throw new IllegalArgumentException("不合法的訂單狀態: " + status);
        }

        Order order = getOrderById(id);
        return transitionStatus(order, status);
    }

    @Transactional
    public Order completeOrder(Long orderId) {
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
    public Order payOrder(Long orderId) {
        Order order = getOrderById(orderId);

        if (!"pending_payment".equals(order.getStatus())) {
            throw new IllegalStateException("只有待付款（pending_payment）的訂單才能付款，目前狀態: " + order.getStatus());
        }

        if (LocalDateTime.now().isAfter(order.getExpiresAt())) {
            expireOrderInNewTransaction(orderId);
            throw new IllegalStateException("訂單已超過付款期限（expiresAt），已自動轉為已過期（expired）並回補庫存");
        }

        return transitionStatus(order, "paid");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireOrderInNewTransaction(Long orderId) {
        Order order = getOrderById(orderId);
        if ("pending_payment".equals(order.getStatus())) {
            transitionStatus(order, "expired");
        }
    }

    private Order transitionStatus(Order order, String targetStatus) {
        String currentStatus = order.getStatus();

        if (currentStatus.equals(targetStatus)) {
            return order;
        }

        Set<String> allowedNext = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowedNext.contains(targetStatus)) {
            throw new IllegalStateException("不允許的訂單狀態流轉: " + currentStatus + " -> " + targetStatus);
        }

        if ("cancelled".equals(targetStatus) || "expired".equals(targetStatus)) {
            restoreStock(order);
        }

        order.setStatus(targetStatus);
        return orderRepository.save(order);
    }

    @Scheduled(fixedDelay = 60_000)
    public void expireOverdueOrders() {
        LocalDateTime now = LocalDateTime.now();

        orderRepository.findByStatusAndExpiresAtBefore("pending_payment", now)
                .forEach(order -> expireSingleOrder(order.getId()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireSingleOrder(Long orderId){
        Order order = orderRepository.findById(orderId).orElse(null);

        if (order == null || !"pending_payment".equals(order.getStatus())) {
            return;
        }
        if( order.getExpiresAt() == null || LocalDateTime.now().isBefore(order.getExpiresAt())) {
            return;
        }

        releaseQuotaAndStock(
                order,
                CustomerProductQuotaLog.STATUS_EXPIRED,
                "超過付款期限，訂單自動過期失效"
        );
        order.setStatus("expired");
        orderRepository.save(order);
    }

    @Transactional
    public Order adminMarkPaid(Long orderId, String reason){
        String normalizedReason = validateAdminReason(reason);
        Order order = getOrderById(orderId);

        if(!"pending_payment".equals(order.getStatus())){
            throw new IllegalStateException("只有待付款（pending_payment）的訂單才能由 Admin 調整為已付款，目前狀態: " + order.getStatus());
        }

        order.setStatus("paid");
        Order savedOrder = orderRepository.save(order);

        for (OrderItem item : savedOrder.getItems()){
            if( savedOrder.getCustomerId() != null){
                quotaLogRepository.save(CustomerProductQuotaLog.builder()
                        .orderId(savedOrder.getId())
                        .customerId(savedOrder.getCustomerId())
                        .productId(item.getProduct().getId())
                        .quantity(item.getQuantity())
                        .status(CustomerProductQuotaLog.STATUS_ADMIN_PAID)
                        .resultReason(normalizedReason)
                        .build());
            }
        }

        return savedOrder;
    }

    @Transactional
    public Order adminCancelOrder(Long orderId, String reason){
        String normalizedReason = validateAdminReason(reason);
        Order order = getOrderById(orderId);

        String currentStatus = order.getStatus();
        if( "cancelled".equals(currentStatus) ){
            return order;
        }

        Set<String> allowedNext = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if(!allowedNext.contains("cancelled")){
            throw new IllegalStateException("不允許的訂單狀態流轉: " + currentStatus + " -> cancelled");
        }

        releaseQuotaAndStock(
                order,
                CustomerProductQuotaLog.STATUS_ADMIN_CANCELLED,
                normalizedReason
        );

        order.setStatus("cancelled");
        return orderRepository.save(order);
    }

    public List<CustomerProductQuotaLog> getQuotaLogsByOrderId(Long orderId){
        getOrderById(orderId);
        return quotaLogRepository.findByOrderIdOrderByIdAsc(orderId);
    }

    private void releaseQuotaAndStock(Order order,Short targetStatus,String resultReason){
        for (OrderItem item : order.getItems()){
            Product product = item.getProduct();
            Long productId = product.getId();

            Product lockedProduct = productRepository.findByIdWithLock(productId)
                    .orElse(product);
            lockedProduct.setStock(lockedProduct.getStock() + item.getQuantity());
            productRepository.save(lockedProduct);

            if(order.getCustomerId() != null){
                quotaRepository.findByCustomerIdAndProductIdWithLock(order.getCustomerId(), productId)
                        .ifPresent(quota -> {
                            int updatedQty = Math.max(0, quota.getPurchasedQuantity() - item.getQuantity());
                            quota.setPurchasedQuantity(updatedQty);
                            quotaRepository.save(quota);
                        });

                CustomerProductQuotaLog log = CustomerProductQuotaLog.builder()
                        .orderId(order.getId())
                        .customerId(order.getCustomerId())
                        .productId(productId)
                        .quantity(item.getQuantity())
                        .status(targetStatus)
                        .resultReason(resultReason)
                        .build();
                quotaLogRepository.save(log);
            }
        }
    }

    private void restoreStock(Order order) {
        for (OrderItem item : order.getItems()) {
            Long productId = item.getProduct().getId();
            Product product = productRepository.findByIdWithLock(productId)
                    .orElseThrow(() -> new IllegalArgumentException("找不到商品，ID: " + productId));
            product.setStock(product.getStock() + item.getQuantity());
            productRepository.save(product);

            quotaRepository.findByCustomerIdAndProductIdWithLock(order.getCustomerId(), productId)
                    .ifPresent(quota -> {
                        int updatedQty = Math.max(0, quota.getPurchasedQuantity() - item.getQuantity());
                        quota.setPurchasedQuantity(updatedQty);
                        quotaRepository.save(quota);
                    });
        }
    }

    private String validateAdminReason(String reason){
        if (reason == null || reason.isBlank()){
            throw new IllegalArgumentException("管理員操作必須填寫原因（resultReason）！");
        }
        return reason.trim();
    }
}