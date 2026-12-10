package com.SYSC4806.MiniShopifyApp.controller;

import com.SYSC4806.MiniShopifyApp.service.CheckoutService;
import com.SYSC4806.MiniShopifyApp.repository.OrderRepository;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;
import com.SYSC4806.MiniShopifyApp.model.Order;
import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.model.User;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.Map;
import com.SYSC4806.MiniShopifyApp.cart.Cart;

@Controller
public class CheckoutController {

    private OrderRepository orderRepository;
    private CheckoutService checkoutService;
    private ProductRepository productRepository;
    private UserRepository userRepository;
    private Cart cart;

    public CheckoutController(OrderRepository orderRepository,
            CheckoutService checkoutService,
            Cart cart, ProductRepository productRepository,
            UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.checkoutService = checkoutService;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cart = cart;
    }

    @GetMapping("/orders/{id}")
    public String showOrder(@PathVariable Long id, Model model, Authentication authentication) {
        Order order = orderRepository.findById(id).orElseThrow();
        User user = userRepository.findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("A user account is required."));
        if (order.getUser() == null) {
            throw new AccessDeniedException("A user account is required.");
        }
        if (!(order.getUser().getId().equals(user.getId()))) {
            throw new AccessDeniedException("Not authorized to view order!");
        }
        model.addAttribute("order", order);
        return "order-confirmation";
    }

    @GetMapping("/checkout")
    public String showCheckout(Model model) {
        model.addAttribute("cartItems", cart.getItems());
        model.addAttribute("products", productRepository.findAllById(cart.getItems().keySet()));
        double total = 0;

        for (Product product : productRepository.findAllById(cart.getItems().keySet())) {
            total += product.getPrice() * cart.getItems().get(product.getId());
        }

        model.addAttribute("total", total);
        return "checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(Model model, Authentication authentication) {
        User user = userRepository.findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("A user account is required."));
        try {
            Order order = checkoutService.checkoutCart(cart.getItems(), user);
            cart.clear();
            return "redirect:/orders/" + order.getId();
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("cartItems", cart.getItems());
            model.addAttribute("products", productRepository.findAllById(cart.getItems().keySet()));
            double total = 0;

            for (Product product : productRepository.findAllById(cart.getItems().keySet())) {
                total += product.getPrice() * cart.getItems().get(product.getId());
            }

            model.addAttribute("total", total);
            return "checkout";
        }
    }
}
