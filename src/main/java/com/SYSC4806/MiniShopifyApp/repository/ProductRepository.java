package com.SYSC4806.MiniShopifyApp.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.SYSC4806.MiniShopifyApp.model.Product;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByShop_IdAndNameIgnoreCase(Long shopId, String name);

    boolean existsByShop_IdAndNameIgnoreCaseAndIdNot(Long shopId, String name, Long id);

    List<Product> findByShop_Id(Long shopId);

    @Query("SELECT p FROM Product p WHERE p.shop.id = :shopId " + "AND p.inventory <= p.threshold")
    List<Product> findLowStockProductsByShopId(@Param("shopId") Long shopId);

    Page<Product> findByShop_IdAndNameContainingIgnoreCase(Long shopId, String name, Pageable pageable);

    Page<Product> findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(Long shopId, String name, int inventory, Pageable pageable);

}