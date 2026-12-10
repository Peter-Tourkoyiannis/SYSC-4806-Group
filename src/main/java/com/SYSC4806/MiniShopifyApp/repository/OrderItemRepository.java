package com.SYSC4806.MiniShopifyApp.repository;

import java.util.List;
import com.SYSC4806.MiniShopifyApp.model.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    boolean existsByProduct_Shop_Id(Long shopId);

    List<OrderItem> findByProduct_Shop_Id(Long shopId);
}
