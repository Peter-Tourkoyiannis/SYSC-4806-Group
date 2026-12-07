package com.SYSC4806.MiniShopifyApp.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.SYSC4806.MiniShopifyApp.model.Shop;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ShopRepository extends JpaRepository<Shop, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    //This query helps get a partial or full match on the requested tag
    @Query("""
        select distinct s from Shop s left join s.tags t where
                lower(s.name) like lower(concat('%', :q, '%')) or
                lower(t) like lower(concat('%', :q, '%'))""")
    Page<Shop> findByQ(String q, Pageable pageable);

    List<Shop> findByMerchant_NameIgnoreCase(String merchantName);

    List<Shop> findByMerchant_Id(Long merchantId);
}