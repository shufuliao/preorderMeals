package com.example.preordermeals;

import com.example.preordermeals.dto.CreateOrderRequest;
import com.example.preordermeals.dto.OrderItemRequest;
import com.example.preordermeals.entity.Order;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ExceptionHandlerIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void shouldReturn404AndNotFoundCodeWhenOrderDoesNotExist() throws Exception {
        mockMvc.perform(get("/orders/999999")
                        .header("X-Customer-Id", "100"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void shouldReturn403AndForbiddenCodeWhenCustomerIsNotOwner() throws Exception {
        Product product = productRepository.save(Product.builder()
                .name("測試便當")
                .price(100)
                .stock(10)
                .pickupDate(LocalDate.now().plusDays(1))
                .orderDeadline(LocalDateTime.now().plusHours(3))
                .build());

        OrderItemRequest itemReq = new OrderItemRequest();
        itemReq.setProductId(product.getId());
        itemReq.setQuantity(1);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(List.of(itemReq));

        Order order = orderService.createOrder(100L, request);

        mockMvc.perform(get("/orders/{orderId}", order.getId())
                        .header("X-Customer-Id", "200"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }
}