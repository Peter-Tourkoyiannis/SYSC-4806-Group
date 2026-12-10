package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;

import static org.mockito.Mockito.*;

class ProductServiceTest {

    private ProductRepository productRepository;
    private ProductService productService;

    @BeforeEach
    void setUp() {

        productRepository = mock(ProductRepository.class);
        productService = new ProductService(productRepository);

    }

    @Test
    void testGetLowStockProductsByShopId() {

        Long shopId = 1L;

        Product product = new Product();
        product.setName("Laptop");
        product.setInventory(3);
        product.setThreshold(5);

        when(productRepository.findLowStockProductsByShopId(shopId)).thenReturn(List.of(product));
            List<Product> result = productService.getLowStockProductsByShopId(shopId);
            assertEquals(1, result.size());
            assertEquals(product, result.get(0));
        verify(productRepository).findLowStockProductsByShopId(shopId);
    }

    @Test
    void testGetNoLowStockProducts() {

        Long shopId = 1L;

        when(productRepository.findLowStockProductsByShopId(shopId)).thenReturn(List.of());
            List<Product> result = productService.getLowStockProductsByShopId(shopId);
            assertTrue(result.isEmpty());
        verify(productRepository).findLowStockProductsByShopId(shopId);
    }

}