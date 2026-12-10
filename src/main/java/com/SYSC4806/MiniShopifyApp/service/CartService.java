package com.SYSC4806.MiniShopifyApp.service;

import com.SYSC4806.MiniShopifyApp.model.SavedCart;
import com.SYSC4806.MiniShopifyApp.model.User;
import com.SYSC4806.MiniShopifyApp.model.Order;
import com.SYSC4806.MiniShopifyApp.repository.SavedCartRepository;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@Transactional
public class CartService {

    private final SavedCartRepository savedCartRepository;
    private final UserRepository userRepository;
    private final CheckoutService checkoutService;

    public CartService(
            SavedCartRepository savedCartRepository,
            UserRepository userRepository,
            CheckoutService checkoutService) {

        this.savedCartRepository = savedCartRepository;
        this.userRepository = userRepository;
        this.checkoutService = checkoutService;
    }

    private User findUser(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow();
    }

    private SavedCart getOrCreateCart(String username) {
        User user = findUser(username);

        return savedCartRepository.findByUser(user)
                .orElseGet(() ->
                        savedCartRepository.save(new SavedCart(user)));
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> getItems(String username) {
        User user = findUser(username);

        return savedCartRepository.findByUser(user)
                .map(SavedCart::getItems)
                .orElse(Map.of());
    }

    public void add(String username, Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Invalid quantity");
        }

        SavedCart cart = getOrCreateCart(username);

        Map<Long, Integer> items = new HashMap<>(cart.getItems());

        items.merge(productId, quantity, Integer::sum);

        cart.replaceItems(items);
    }

    public void update(String username, Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Invalid quantity");
        }

        savedCartRepository.findByUser(findUser(username))
                .ifPresent(cart -> {
                    Map<Long, Integer> items =
                            new HashMap<>(cart.getItems());

                    if (items.containsKey(productId)) {
                        items.put(productId, quantity);
                        cart.replaceItems(items);
                    }
                });
    }

    public void remove(String username, Long productId) {
        savedCartRepository.findByUser(findUser(username))
                .ifPresent(cart -> {
                    Map<Long, Integer> items =
                            new HashMap<>(cart.getItems());

                    items.remove(productId);
                    cart.replaceItems(items);
                });
    }

    public void clear(String username) {
        savedCartRepository.findByUser(findUser(username))
                .ifPresent(cart -> cart.replaceItems(Map.of()));
    }

    @Transactional(readOnly = true)
    public int getItemCount(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .flatMap(savedCartRepository::findByUser)
                .map(cart -> cart.getItems().values()
                        .stream()
                        .mapToInt(Integer::intValue)
                        .sum())
                .orElse(0);
    }

    public Order checkout(String username) {
        Order order = checkoutService.checkoutCart(getItems(username), findUser(username));

        clear(username);

        return order;
    }
}