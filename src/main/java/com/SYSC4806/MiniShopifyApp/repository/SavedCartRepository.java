package com.SYSC4806.MiniShopifyApp.repository;

import com.SYSC4806.MiniShopifyApp.model.SavedCart;
import com.SYSC4806.MiniShopifyApp.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SavedCartRepository
        extends JpaRepository<SavedCart, Long> {

    Optional<SavedCart> findByUser(User user);
}