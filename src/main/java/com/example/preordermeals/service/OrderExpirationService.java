package com.example.preordermeals.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OrderExpirationService {
    private final OrderService orderService;

    public void cancelExpiredOrders(){
        orderService.expireOverdueOrders();
    }
}
