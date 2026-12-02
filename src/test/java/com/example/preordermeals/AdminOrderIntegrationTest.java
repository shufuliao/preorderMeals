package com.example.preordermeals;

import com.example.preordermeals.entity.Order;
import com.example.preordermeals.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminOrderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void completeOrderWithoutTokenShouldReturn401() throws Exception {
        mockMvc.perform(post("/admin/orders/1/complete"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("UNAUTHORIZED")));
    }

    @Test
    void completeNonExistentOrderShouldReturn404() throws Exception {
        mockMvc.perform(post("/admin/orders/99999/complete")
                        .header("X-Admin-Token", "admin-secret"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void completeUnpaidOrderShouldReturn409Conflict() throws Exception {
        Order saved = orderRepository.save(Order.builder()
                .customerId("cust-001")
                .status("pending_payment")
                .total(200)
                .pickupDate(LocalDate.now().plusDays(1))
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .build());

        mockMvc.perform(post("/admin/orders/" + saved.getId() + "/complete")
                        .header("X-Admin-Token", "admin-secret"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE_TRANSITION"));
    }
}