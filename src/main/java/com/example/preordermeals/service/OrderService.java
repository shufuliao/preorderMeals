package com.example.preordermeals.service;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.*;
import com.example.preordermeals.exception.BusinessException;
import com.example.preordermeals.exception.ConflictException;
import com.example.preordermeals.exception.ForbiddenException;
import com.example.preordermeals.exception.ResourceNotFoundException;
import com.example.preordermeals.repository.CustomerProductQuotaLogRepository;
import com.example.preordermeals.repository.CustomerProductQuotaRepository;
import com.example.preordermeals.repository.OrderRepository;
import com.example.preordermeals.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CustomerProductQuotaRepository quotaRepository;
    private final CustomerProductQuotaLogRepository quotaLogRepository;

    private static final Set<String> ALLOWED_STATUS = Set.of(
            "pending_payment", "paid", "cancelled", "completed", "expired"
    );

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "pending_payment", Set.of("paid", "cancelled", "expired"),
            "paid", Set.of("completed", "cancelled"),
            "cancelled", Set.of(),
            "completed", Set.of(),
            "expired", Set.of()
    );

    @Transactional
    public Order createOrder(Long customerId, CreateOrderRequest request) {
        if( customerId == null){
            throw new ForbiddenException("缺少會員身分識別");
        }
        if(request == null){
            throw new ForbiddenException("缺少會員新增資訊");
        }
        if(request.getItems() == null || request.getItems().isEmpty()){
            throw new BusinessException("INVALID_REQUEST", HttpStatus.BAD_REQUEST, "訂單至少需要一項商品");
        }
        String normalizedKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : null;
        LocalDateTime now = LocalDateTime.now();
        String customerStr = String.valueOf(customerId);

        if(normalizedKey != null){
            Optional<Order> existingOrder = orderRepository.findByCustomerIdAndIdempotencyKey(customerStr, normalizedKey);
            if(existingOrder.isPresent()){
                return  existingOrder.get();
            }
        }

        Order order = Order.builder()
                .customerId(customerStr)
                .status("pending_payment")
                .expiresAt(now.plusMinutes(15))
                .idempotencyKey(normalizedKey)
                .build();

        int total = 0;
        LocalDate earliestPickupDate = null;

        List<OrderItemRequest> sortedItems = request.getItems().stream().sorted(Comparator.comparing(OrderItemRequest::getProductId)).toList();

        for (OrderItemRequest itemReq : sortedItems) {
            Product product = productRepository.findByIdWithLock(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("找不到商品，ID:" + itemReq.getProductId()));

            if (now.isAfter(product.getOrderDeadline())) {
                throw new ConflictException("ORDER_DEADLINE_PASSED", "已超過商品 [" + product.getName() + "] 的預購結單時間！");
            }
            if (product.getStock() < itemReq.getQuantity()) {
                throw new ConflictException("INSUFFICIENT_STOCK", "商品 [" + product.getName() + "] 庫存不足！");
            }

            CustomerProductQuota quota = null;
            if (product.getPerCustomerLimit() != null) {
                quota = quotaRepository.findByCustomerIdAndProductIdWithLock(customerStr, product.getId())
                        .orElseGet(() -> CustomerProductQuota.builder()
                                .customerId(customerStr)
                                .productId(product.getId())
                                .purchasedQuantity(0)
                                .build());

                int nextPurchasedQty = quota.getPurchasedQuantity() + itemReq.getQuantity();
                if (nextPurchasedQty > product.getPerCustomerLimit()) {
                    throw new ConflictException(
                            "PURCHASE_LIMIT_EXCEEDED",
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

        Order savedOrder;
        try {
            savedOrder = orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            if(normalizedKey != null){
                return findExistingByIdempotencyKeyInNewTx(customerStr,normalizedKey).orElseThrow(() -> ex);
            }

            throw ex;
        }

        recordQuotaLogs(savedOrder, CustomerProductQuotaLog.STATUS_PENDING_PAYMENT, null);
        return savedOrder;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<Order> findExistingByIdempotencyKeyInNewTx(String customerId, String idempotencyKey) {
        return orderRepository.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
    }

    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("找不到該筆訂單，ID:" + orderId));
    }

    public Order getOrderByIdForCustomer(Long orderId, Long customerId) {
        Order order = getOrderById(orderId);
        validateOrderOwner(order, customerId);
        return order;
    }

    @Transactional
    public Order updateOrderStatus(Long id, String status) {
        if (!ALLOWED_STATUS.contains(status)) {
            throw new BusinessException("INVALID_REQUEST", HttpStatus.BAD_REQUEST, "不合法的訂單狀態: " + status);
        }

        Order order = getOrderById(id);
        return transitionStatus(order, status);
    }

    @Transactional
    public Order updateOrderStatusForCustomer(Long id, String status, Long customerId) {
        Order order = getOrderByIdForCustomer(id, customerId);
        if (!ALLOWED_STATUS.contains(status)) {
            throw new BusinessException("INVALID_REQUEST", HttpStatus.BAD_REQUEST, "不合法的訂單狀態: " + status);
        }
        if (!"cancelled".equals(status)) {
            throw new ConflictException("INVALID_STATE_TRANSITION", "一般會員僅可將訂單狀態更新為 cancelled，目前請求狀態: " + status);
        }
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

    @Transactional
    public Order cancelOrderForCustomer(Long orderId, Long customerId) {
        Order order = getOrderByIdForCustomer(orderId, customerId);
        return transitionStatus(order, "cancelled");
    }

    public Page<Order> getAllOrders(String customerId, String status, Pageable pageable) {
        String normalizedCustomerId = (customerId != null && !customerId.trim().isEmpty())
                ? customerId.trim()
                : null;
        String normalizedStatus = (status != null && !status.trim().isEmpty())
                ? status.trim()
                : null;

        if (normalizedCustomerId != null && normalizedStatus != null) {
            return orderRepository.findByCustomerIdAndStatus(normalizedCustomerId, normalizedStatus, pageable);
        }
        else if (normalizedCustomerId != null){
            return orderRepository.findByCustomerId(normalizedCustomerId, pageable);
        } else if (normalizedStatus != null){
            return orderRepository.findByStatus(normalizedStatus, pageable);
        }
        return orderRepository.findAll(pageable);
    }

    @Transactional
    public Order payOrder(Long orderId){
        Order order = getOrderById(orderId);
        return executePayOrder(order);
    }

    private Order transitionStatus(Order order, String targetStatus) {
        Short logStatus = null;
        String reason = null;

        if ("cancelled".equals(targetStatus)) {
            logStatus = CustomerProductQuotaLog.STATUS_USER_CANCELLED;
            reason = "會員取消訂單，釋放庫存與限購額度";
        } else if ("expired".equals(targetStatus)) {
            logStatus = CustomerProductQuotaLog.STATUS_EXPIRED;
            reason = "訂單逾期失效，釋放庫存與限購額度";
        }

        return applyStatusTransition(order, targetStatus, logStatus, reason);
    }

    @Scheduled(fixedDelay = 60_000)
    public void expireOverdueOrders() {
        LocalDateTime now = LocalDateTime.now();

        orderRepository.findByStatusAndExpiresAtBefore("pending_payment", now)
                .forEach(order -> expireSingleOrder(order.getId()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireSingleOrder(Long orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        expireOrderIfOverdue(order);
    }

    @Transactional
    public Order adminMarkPaid(Long orderId, String reason) {
        String normalizedReason = validateAdminReason(reason);
        Order order = getOrderById(orderId);

        if (!"pending_payment".equals(order.getStatus())) {
            throw new ConflictException("INVALID_STATE_TRANSITION", "只有待付款（pending_payment）的訂單才能由 Admin 調整為已付款，目前狀態: " + order.getStatus());
        }

        Order updatedOrder = applyStatusTransition(order, "paid", null, null);
        recordQuotaLogs(updatedOrder, CustomerProductQuotaLog.STATUS_ADMIN_PAID, normalizedReason);
        return updatedOrder;
    }

    @Transactional
    public Order adminCancelOrder(Long orderId, String reason) {
        String normalizedReason = validateAdminReason(reason);
        Order order = getOrderById(orderId);

        return applyStatusTransition(
                order,
                "cancelled",
                CustomerProductQuotaLog.STATUS_ADMIN_CANCELLED,
                normalizedReason
        );
    }

    public List<CustomerProductQuotaLog> getQuotaLogsByOrderId(Long orderId) {
        getOrderById(orderId);
        return quotaLogRepository.findByOrderIdOrderByIdAsc(orderId);
    }

    private Order applyStatusTransition(
            Order order,
            String targetStatus,
            Short quotaLogStatus,
            String reason
    ) {
        String currentStatus = order.getStatus();

        if (targetStatus.equals(currentStatus)) {
            return order;
        }

        Set<String> allowedNext = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowedNext.contains(targetStatus)) {
            throw new ConflictException("INVALID_STATE_TRANSITION", "不允許的訂單狀態流轉: " + currentStatus + " -> " + targetStatus);
        }

        if ("cancelled".equals(targetStatus) || "expired".equals(targetStatus)) {
            releaseQuotaAndStock(order, quotaLogStatus, reason);
        }

        order.setStatus(targetStatus);
        return orderRepository.save(order);
    }

    private void releaseQuotaAndStock(Order order, Short targetStatus, String resultReason) {
        List<OrderItem> items = order.getItems() == null ? List.of() : order.getItems();
        List<OrderItem> sortedItems = items.stream()
                .filter(item -> item != null && item.getProduct() != null && item.getProduct().getId() != null)
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (OrderItem item : sortedItems) {
            Product product = item.getProduct();
            Long productId = product.getId();

            Product lockedProduct = productRepository.findByIdWithLock(productId)
                    .orElse(product);
            lockedProduct.setStock(lockedProduct.getStock() + item.getQuantity());
            productRepository.save(lockedProduct);

            if (order.getCustomerId() != null) {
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

    private void recordQuotaLogs(Order order, Short status, String resultReason) {
        if (order.getCustomerId() == null || order.getItems() == null) {
            return;
        }
        for (OrderItem item : order.getItems()) {
            if (item == null || item.getProduct() == null || item.getProduct().getId() == null) {
                continue;
            }
            quotaLogRepository.save(CustomerProductQuotaLog.builder()
                    .orderId(order.getId())
                    .customerId(order.getCustomerId())
                    .productId(item.getProduct().getId())
                    .quantity(item.getQuantity())
                    .status(status)
                    .resultReason(resultReason)
                    .build());
        }
    }

    private void validateOrderOwner(Order order, Long customerId) {
        if (customerId == null || !String.valueOf(customerId).equals(order.getCustomerId())) {
            throw new ForbiddenException("無權存取或操作此筆訂單，訂單編號: " + order.getId());
        }
    }

    private String validateAdminReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("INVALID_REQUEST", HttpStatus.BAD_REQUEST, "管理員操作必須填寫原因（resultReason）！");
        }
        return reason.trim();
    }

    private Order executePayOrder(Order order){
        if(!"pending_payment".equals(order.getStatus())){
            throw new ConflictException("INVALID_STATE_TRANSITION", "只有待付款（pending_payment）的訂單才能付款，目前狀態:" + order.getStatus());
        }

        if(order.getExpiresAt() != null && LocalDateTime.now().isAfter(order.getExpiresAt())){
            expireOrderNewTransaction(order.getId());
            throw new ConflictException("ORDER_EXPIRED", "訂單已超過付款期限（expiresAt），已自動轉為已過期（expired）並回補庫存");
        }

        return transitionStatus(order, "paid");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireOrderNewTransaction(Long orderId){
        Order order = getOrderById(orderId);
        expireOrderIfOverdue(order);
    }

    @Transactional
    public Order payOrderForCustomer(Long orderId, Long customerId){
        Order order = getOrderByIdForCustomer(orderId, customerId);
        return executePayOrder(order);
    }

    private void expireOrderIfOverdue(Order order){
        if(order == null || !"pending_payment".equals(order.getStatus())){
            return;
        }
        if(order.getExpiresAt() == null || LocalDateTime.now().isBefore(order.getExpiresAt())){
            return;
        }

        applyStatusTransition(
                order,
                "expired",
                CustomerProductQuotaLog.STATUS_EXPIRED,
                "超過付款期限，訂單自動過期失效"
        );
    }
}