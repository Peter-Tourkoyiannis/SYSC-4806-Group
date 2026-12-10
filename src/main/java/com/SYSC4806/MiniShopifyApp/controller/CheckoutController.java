package com.SYSC4806.MiniShopifyApp.controller;

import com.SYSC4806.MiniShopifyApp.service.CartService;
import com.SYSC4806.MiniShopifyApp.repository.OrderRepository;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.model.Order;
import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.model.User;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import java.util.Comparator;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;
import java.util.List;

@Controller
public class CheckoutController {

    private final OrderRepository orderRepository;
    private final CartService cartService;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CheckoutController(
            OrderRepository orderRepository,
            CartService cartService,
            ProductRepository productRepository,
            UserRepository userRepository) {

        this.orderRepository = orderRepository;
        this.cartService = cartService;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/orders/{id}")
    public String showOrder(@PathVariable Long id, Model model, Authentication authentication) {
        model.addAttribute("order", requireOwnedOrder(id, authentication));
        return "order-confirmation";
    }

    @GetMapping("/orders/{id}/detail")
    public String showOrderDetail(@PathVariable Long id, Model model, Authentication authentication) {
        model.addAttribute("order", requireOwnedOrder(id, authentication));
        return "order-detail";
    }

    private Order requireOwnedOrder(Long id, Authentication authentication) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        User user = userRepository.findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("A user account is required."));
        if (order.getUser() == null || !order.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Not authorized to view order!");
        }
        return order;
    }

    @GetMapping("/orders")
    public String showOrderHistory(Model model, Authentication authentication) {
        User user = userRepository.findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("A user account is required."));
        List<Order> orderHistory = orderRepository.findByUser(user);
        orderHistory.sort(Comparator.comparing(Order::getCreatedAt).reversed());
        model.addAttribute("orderHistory", orderHistory);
        return "my-orders";
    }

    @GetMapping("/checkout")
    public String showCheckout(
            Model model,
            Authentication authentication) {

        populateCheckoutModel(model, authentication.getName());

        return "checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(
            Model model,
            Authentication authentication) {

        String username = authentication.getName();

        try {
            Order order = cartService.checkout(username);

            return "redirect:/orders/" + order.getId();

        } catch (IllegalArgumentException e) {

            model.addAttribute("error", e.getMessage());

            populateCheckoutModel(model, username);

            return "checkout";
        }
    }

    private void populateCheckoutModel(Model model, String username) {

        Map<Long, Integer> items = cartService.getItems(username);

        List<Product> products =
                productRepository.findAllById(items.keySet());

        double total = 0;

        for (Product product : products) {
            total += product.getPrice() * items.get(product.getId());
        }

        model.addAttribute("cartItems", items);
        model.addAttribute("products", products);
        model.addAttribute("total", total);
    }
}
