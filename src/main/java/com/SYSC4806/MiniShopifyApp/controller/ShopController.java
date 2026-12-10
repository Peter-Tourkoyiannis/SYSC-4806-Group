package com.SYSC4806.MiniShopifyApp.controller;

import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.model.Shop;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.repository.ShopRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Controller
public class ShopController {

    private ShopRepository shopRepository;
    private ProductRepository productRepository;

    public ShopController(ShopRepository shopRepository, ProductRepository productRepository) {
        this.shopRepository = shopRepository;
        this.productRepository = productRepository;
    }

    @GetMapping("/shops")
    public String listShops(@RequestParam(defaultValue = "") String q,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam (defaultValue = "name-asc") String sort,
                            Model model) {

        Sort order = switch (sort){
            case "name-desc" -> Sort.by("name").descending();
            case "latest" -> Sort.by("id").descending();
            case "oldest" -> Sort.by("id").ascending();
            default -> Sort.by("name").ascending();
        };

        Page<Shop> shops = shopRepository.findByQ(q.trim(),
                PageRequest.of(Math.max(page, 0), 9, order));

        model.addAttribute("shops", shops);
        model.addAttribute("q", q.trim());
        model.addAttribute("sort", sort);
        return "shops";
    }

    @GetMapping("/shops/{id}")
    public String storefront(@PathVariable Long id,
                             @RequestParam(defaultValue = "") String q,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "name-asc") String sort,
                             Model model) {
        Shop shop = shopRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shop not found"));

        Sort order = switch (sort) {
            case "name-desc" -> Sort.by("name").descending();
            case "price-asc" -> Sort.by("price").ascending();
            case "price-desc" -> Sort.by("price").descending();
            default -> Sort.by("name").ascending();
        };

        Page<Product> products = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(id, q.trim(), 0, PageRequest.of(Math.max(page, 0), 9, order));

        model.addAttribute("shop", shop);
        model.addAttribute("products", products);
        model.addAttribute("q", q.trim());
        model.addAttribute("sort", sort);
        return "storefront";
    }

    @GetMapping("/shops/{shopId}/products/{productId}")
    public String productDetails(@PathVariable Long shopId, @PathVariable Long productId, Model model) {

        Product product = productRepository.findById(productId).
                filter(p -> p.getShop().getId().equals(shopId)).orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        model.addAttribute("product", product);
        model.addAttribute("shop", product.getShop());
        return "product-details";
    }
}
