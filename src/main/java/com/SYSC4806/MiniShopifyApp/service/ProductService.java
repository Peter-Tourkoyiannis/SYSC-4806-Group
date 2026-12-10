package com.SYSC4806.MiniShopifyApp.service;

import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> getLowStockProductsByShopId(Long shopId) {
        return productRepository.findLowStockProductsByShopId(shopId);
    }
}