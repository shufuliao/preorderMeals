package com.example.preordermeals;

import com.example.preordermeals.dto.UpdateProductRequest;
import com.example.preordermeals.exception.BusinessException;
import com.example.preordermeals.exception.ResourceNotFoundException;
import com.example.preordermeals.repository.ProductRepository;
import com.example.preordermeals.service.ProductService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProductServiceTest {
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void updateProductWhenNotFoundShouldThrowResourceNotFoundException(){
        UpdateProductRequest request = new UpdateProductRequest();
        request.setName("新便當名稱");

        when(productRepository.findByIdWithLock(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                ()->productService.updateProduct(999L, request));
    }

    @Test
    void updateProductWhenBlankNameShouldThrowBusinessException(){
        UpdateProductRequest request = new UpdateProductRequest();
        request.setName("   ");

        when(productRepository.findByIdWithLock(1L))
                .thenReturn(Optional.of(com.example.preordermeals.entity.Product.builder().id(1L).name("原名稱").build()));

        assertThrows(BusinessException.class,
                ()->productService.updateProduct(1L,request));
    }
}
