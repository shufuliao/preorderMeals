package com.example.preordermeals.controller;

import com.example.preordermeals.dto.UpdateProductRequest;
import com.example.preordermeals.entity.Product;
import com.example.preordermeals.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/products")
@RequiredArgsConstructor
public class AdminProductController {
    private final ProductService productService;

    @PatchMapping("/{id}")
    public ResponseEntity<Product> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductRequest request
            ){
        Product updated_product = productService.updateProduct(id, request);
        return ResponseEntity.ok(updated_product);
    }
}
