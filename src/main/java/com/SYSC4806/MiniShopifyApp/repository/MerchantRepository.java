package com.SYSC4806.MiniShopifyApp.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.SYSC4806.MiniShopifyApp.model.Merchant;

import java.util.List;
import java.util.Optional;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {
    List<Merchant> findAllByNameIgnoreCase(String name);
    Optional<Merchant> findByUser_UsernameIgnoreCase(String username);
}