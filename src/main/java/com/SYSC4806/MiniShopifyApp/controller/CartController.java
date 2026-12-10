package com.SYSC4806.MiniShopifyApp.controller;

import com.SYSC4806.MiniShopifyApp.service.CartService;
import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

@Controller
public class CartController {

    private final CartService cartService;
    private final ProductRepository productRepository;

    public CartController(CartService cartService,
                          ProductRepository productRepository) {
        this.cartService = cartService;
        this.productRepository = productRepository;
    }

    @GetMapping("/cart")
    public String viewCart(Model model,
                           Authentication authentication) {

        String username = authentication.getName();

        Map<Long, Integer> items = cartService.getItems(username);

        List<Product> products =
                productRepository.findAllById(items.keySet());

        // Collect the IDs of products that still exist
        Set<Long> existingIds = new HashSet<>();

        for (Product product : products) {
            existingIds.add(product.getId());
        }

        // Remove products that no longer exist
        for (Long productId : items.keySet()) {
            if (!existingIds.contains(productId)) {
                cartService.remove(username, productId);

                model.addAttribute("warning",
                        "Some products are no longer available and have been removed.");
            }
        }

        // Retrieve the updated cart contents
        items = cartService.getItems(username);

        double total = 0;

        for (Product product : products) {
            total += product.getPrice()
                    * items.getOrDefault(product.getId(), 0);
        }

        model.addAttribute("products", products);
        model.addAttribute("quantities", items);
        model.addAttribute("total", total);
        model.addAttribute("cartItemCount",
                cartService.getItemCount(username));

        return "cart";
    }

    @PostMapping("/cart/add")
    public String addToCart(
            @RequestParam("productId") Long productId,
            @RequestParam("quantity") int quantity,
            RedirectAttributes redirectAttributes,
            Authentication authentication) {

        String username = authentication.getName();

        Optional<Product> result =
                productRepository.findById(productId);

        if (result.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "error", "Product not found");
            return "redirect:/cart";
        }

        Product product = result.get();

        if (quantity <= 0) {
            redirectAttributes.addFlashAttribute(
                    "error", "Invalid quantity");
            return "redirect:/cart";
        }

        int currentQuantity = cartService.getItems(username)
                .getOrDefault(productId, 0);

        if (quantity > product.getInventory() - currentQuantity) {
            redirectAttributes.addFlashAttribute(
                    "error", "Not enough stock");
            return "redirect:/cart";
        }

        cartService.add(username, productId, quantity);

        return "redirect:/cart";
    }

    @PostMapping("/cart/update")
    public String updateCart(
            @RequestParam("productId") Long productId,
            @RequestParam("quantity") int quantity,
            RedirectAttributes redirectAttributes,
            Authentication authentication) {

        String username = authentication.getName();

        Optional<Product> result =
                productRepository.findById(productId);

        if (result.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "error", "Product not found");
            return "redirect:/cart";
        }

        Product product = result.get();

        if (!cartService.getItems(username).containsKey(productId)) {
            redirectAttributes.addFlashAttribute(
                    "error", "Product is not in the cart");
            return "redirect:/cart";
        }

        if (quantity <= 0) {
            redirectAttributes.addFlashAttribute(
                    "error", "Invalid quantity");
            return "redirect:/cart";
        }

        if (quantity > product.getInventory()) {
            redirectAttributes.addFlashAttribute(
                    "error", "Not enough stock");
            return "redirect:/cart";
        }

        cartService.update(username, productId, quantity);

        return "redirect:/cart";
    }

    @PostMapping("/cart/remove")
    public String removeFromCart(
            @RequestParam("productId") Long productId,
            Authentication authentication) {

        String username = authentication.getName();

        cartService.remove(username, productId);

        return "redirect:/cart";
    }
}