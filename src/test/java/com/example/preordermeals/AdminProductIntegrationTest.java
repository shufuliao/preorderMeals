package com.example.preordermeals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminProductIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void patchProductWithoutTokenShouldReturn401() throws Exception {
        mockMvc.perform(patch("/admin/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 170}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("UNAUTHORIZED")));
    }

    @Test
    void patchNonExistentProductShouldReturn404() throws Exception {
        mockMvc.perform(patch("/admin/products/99999")
                        .header("X-Admin-Token", "admin-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 170}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void patchProductWithNegativeStockShouldReturn422() throws Exception {
        mockMvc.perform(patch("/admin/products/1")
                        .header("X-Admin-Token", "admin-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stock\": -5}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }

    @Test
    void patchProductWithValidTokenShouldUpdatePartialFields() throws Exception{
        mockMvc.perform(patch("/admin/products/1")
                    .header("X-Admin-Token", "admin-secret")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"price\": 185, \"stock\": 50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(185))
                .andExpect(jsonPath("$.stock").value(50))
                .andExpect(jsonPath("$.name").isNotEmpty());
    }
}